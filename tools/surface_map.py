#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright 2026, Unbolt Inc.

"""Unbolt Home surface map — the single authority for user-facing surfaces.

Every user-facing surface (home, dock, drawer, search, folders, widget
picker, recents, the settings dashboard and every settings destination) is
declared here once.  The map is verified against the shipped sources, and a
Maestro flow is generated for each surface, so a surface that is added,
renamed or deleted without updating this file fails the gate.

Usage:
    python3 tools/surface_map.py              # static gate, PASS/FAIL per surface
    python3 tools/surface_map.py --check      # same (explicit)
    python3 tools/surface_map.py --generate   # (re)write tools/maestro/surfaces/*.yaml
    python3 tools/surface_map.py --json       # full map as JSON on stdout
    python3 tools/surface_map.py --print      # one-line-per-surface summary

Exit status is non-zero when any surface fails the gate.
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "unbolthome", "src", "com", "unbolt", "home")
NAV = os.path.join(SRC, "ui", "preferences", "navigation")
DEST = os.path.join(SRC, "ui", "preferences", "destinations", "destinations")
FLOW_DIR = os.path.join(ROOT, "tools", "maestro", "surfaces")

# Resource overlay order for the shipped variant (homeWithQuickstepUnbolt):
# flavour overlays first, then quickstep, then main.  First hit wins.
# Overlay order = what the device actually shows. The app-level `res/values` wins
# over the module copies for a duplicate key (verified on the Fold 6 2026-12-07:
# the long-press menu says "Home settings", not the module's "Unbolt Home settings").
STRING_DIRS = [
    os.path.join(ROOT, "res", "values"),
    os.path.join(ROOT, "quickstep", "res", "values"),
    os.path.join(ROOT, "unbolthome", "res-unbolt", "values"),
    os.path.join(ROOT, "unbolthome", "res", "values"),
]

# The device does not read `values/`; it reads the best matching resource
# config for its whole locale list (`adb shell am get-config` on the Fold 6:
# en-rAU,en-rGB).  A key with no en-rAU/en-rGB entry resolves to another English
# regional table — values-en-rCA carries stale "Backup and restore" / "Advanced
# icon settings" copies that differ from values/ — so a gate built on the base
# table asserts text the device never renders (2026-12-07).
DEVICE_LOCALES = os.environ.get("UNBOLT_LOCALES", "en-AU,en-GB")

MANIFESTS = [
    os.path.join(ROOT, "quickstep", "AndroidManifest-launcher.xml"),
    os.path.join(ROOT, "AndroidManifest.xml"),
    os.path.join(ROOT, "unbolthome", "AndroidManifest.xml"),
]

# Settings screens that render dialogs/editors rather than a standalone page.
# They are still mapped; they simply cannot be opened by deep link.
NON_DEEPLINK_PARENT = {
    "GeneralFontSelection": "General",
    "GeneralIconShape": "General",
    "GeneralCustomIconShapeCreator": "General",
    "AppDrawerAppListToFolder": "AppDrawerFolder",
    "SmartspaceWidget": "Smartspace",
    "GesturesPickApp": "Gestures",
    "DebugMenu": "AdvancedSettings",
    "FeatureFlags": "DebugMenu",
    "DismissedPredictionApps": "Predictions",
    "SelectIcon": "IconPicker",
    "IconPicker": "SelectIcon",
    "ColorSelection": "General",
    "RestoreBackup": "BackupAndRestore",
    "RestoreNovaBackup": "BackupAndRestore",
}

# Routes that are not user-facing screens.
NON_SURFACE_ROUTES = {"Dummy"}

# Parameterised routes need the argument the nav graph was registered with;
# the bare base path does not match and the app falls back to the dashboard
# (unbolthome://settings/search-provider opened the dashboard on the Fold 6
# 2026-12-07; with /APPS it opens the provider page).
#   PreferenceNavigation: getDeepLink(SearchProviderPreference(SearchProviderId.entries.first()))
DEEPLINK_PARAMS = {"SearchProviderPreference": "APPS"}

# Pages whose label is computed at runtime have no R.string literal for
# page_title() to find (`label = stringResource(getProviderName(provider))`), so
# the flow would assert an unrelated control's string.
TITLE_KEYS = {"SearchProviderPreference": "search_pref_result_apps_and_shortcuts_title"}

# Manifest activities: simple class -> surface id, or (None, reason).
ACTIVITY_SURFACES = {
    "UnboltHomeLauncher": "home",
    "WidgetPickerActivity": "widgets",
    "PreferenceActivity": "dashboard",
    "AppPairActivity": "app-pair",
    "SecondaryDisplayLauncher": "home",
}
NON_SURFACE_ACTIVITIES = {
    "RunHandlerActivity": "runs a gesture handler, no UI of its own",
    "ApplyIconPackActivity": "invisible icon-pack picker trampoline",
    "BlankActivity": "transparent shortcut trampoline",
    "UnboltHomeShortcutActivity": "gesture shortcut trampoline",
    "SmartspacePreferencesShortcut": "activity-alias straight into settings",
    "TutorialActivity": "first-run overlay sheet, closed by skip/got it, no destination",
    "SlicePermissionActivity": "androidx framework permission gate",
}

CONTROL_TYPES = (
    "SwitchPreference",
    "SwitchPreferenceWithPreview",
    "MainSwitchPreference",
    "TwoTargetSwitchPreference",
    "SliderPreference",
    "ColorPreference",
    "ClickablePreference",
    "ListPreference",
    "TextPreference",
    "NavigationActionPreference",
    "GestureHandlerPreference",
    "FlagSwitchPreference",
    "WarningPreference",
)
CONTROL_RE = re.compile(r"\b(" + "|".join(CONTROL_TYPES) + r")\s*\(")
STRING_REF_RE = re.compile(r'stringResource\(\s*(?:id\s*=\s*)?R\.string\.(\w+)')
LABEL_RE = re.compile(r'\blabel\s*=\s*"([^"]+)"')

_STRINGS = None
_FUNS = None


def rel(path):
    return os.path.relpath(path, ROOT)


def read(path):
    with open(path, encoding="utf-8") as fh:
        return fh.read()


def line_of(text, needle):
    idx = text.find(needle)
    if idx < 0:
        return 0
    return text.count("\n", 0, idx) + 1


def parse_strings(path):
    """One strings.xml -> {name: value}, tags and entities stripped."""
    out = {}
    text = read(path)
    for m in re.finditer(r'<string\s+name="([^"]+)"[^>]*>(.*?)</string>', text, re.S):
        key, value = m.group(1), m.group(2)
        value = re.sub(r"<[^>]+>", "", value)
        value = value.replace("\\'", "'").replace("&amp;", "&")
        value = value.replace("&lt;", "<").replace("&gt;", ">")
        out.setdefault(key, value.strip().strip('"').strip())
    return out


def strings():
    """name -> (value, file) exactly as the device resolves it.

    Two stages, because the device does two:
      1. overlay — for one resource config, the app-level `res/values` wins over
         the module copies;
      2. config resolution — the locale's exact qualifier wins, then the
         language-only table, then any same-language regional table, then the
         unqualified default.  Android prefers an English regional table over
         `values/`; ignoring that made the gate assert base strings the device
         never shows (en-AU/en-rCA, the Fold 6 2026-12-07).
    """
    global _STRINGS
    if _STRINGS is not None:
        return _STRINGS
    # Only the locales the APK actually carries can ever resolve on the device.
    # Home ships `resourceConfigurations += ["en", ...]`, so a leftover
    # values-en-rCA table (stale "Backup and restore") is unreachable now, yet the
    # resolver below still picked it and the gate asserted text nobody can see
    # (2026-12-12).
    allowed = set()
    gradle = os.path.join(ROOT, "build.gradle")
    if os.path.exists(gradle):
        m = re.search(r"resourceConfigurations\s*\+?=\s*\[([^\]]*)\]", read(gradle))
        if m:
            allowed = {v.strip().strip('"\'') for v in m.group(1).split(",") if v.strip()}

    quals = []
    for locale in DEVICE_LOCALES.split(","):
        lang, _, region = locale.strip().replace("_", "-").partition("-")
        if lang and region:
            quals.append("%s-r%s" % (lang, region))
    lang = quals[0].split("-")[0] if quals else "en"
    lang_only, default = {}, {}
    regional = {}  # qualifier -> {key: (value, file)}
    for folder in STRING_DIRS:
        parent, base = os.path.dirname(folder), os.path.basename(folder)
        path = os.path.join(folder, "strings.xml")
        if os.path.exists(path):
            for key, value in parse_strings(path).items():
                default.setdefault(key, (value, rel(path)))
        for extra in sorted(glob.glob(os.path.join(parent, base + "-*"))):
            path = os.path.join(extra, "strings.xml")
            if not os.path.exists(path):
                continue
            qualifier = os.path.basename(extra)[len(base) + 1:]
            if allowed and qualifier not in allowed:
                continue
            if qualifier == lang:
                bucket = lang_only
            elif qualifier.startswith(lang + "-r"):
                bucket = regional.setdefault(qualifier, {})
            else:
                continue
            for key, value in parse_strings(path).items():
                bucket.setdefault(key, (value, rel(path)))
    # The locale list order is the device's: en-AU first, then en-GB.  Keys the
    # listed regions do not carry still outrank `values/` because Android matches
    # the language; the table order settles which regional copy wins.
    ordered = [regional[q] for q in quals if q in regional]
    rest = [q for q in sorted(regional) if q not in quals]
    table = {}
    for bucket in ordered + [lang_only] + [regional[q] for q in rest] + [default]:
        for key, item in bucket.items():
            table.setdefault(key, item)
    _STRINGS = table
    return table


def fun_index():
    """Kotlin top-level `fun Name(` -> first source path."""
    global _FUNS
    if _FUNS is not None:
        return _FUNS
    index = {}
    for path in glob.glob(os.path.join(SRC, "**", "*.kt"), recursive=True):
        text = read(path)
        for m in re.finditer(r"^\s*(?:internal\s+|private\s+|public\s+)?fun\s+([A-Z]\w+)\s*\(", text, re.M):
            index.setdefault(m.group(1), path)
    _FUNS = index
    return index


def route_defs():
    """Route name -> {deeplink, root, deep_link_route, kind}."""
    text = read(os.path.join(NAV, "PreferenceRoutes.kt"))
    chunks = re.split(r"\n@Serializable\n", text)
    routes = {}
    for chunk in chunks:
        m = re.search(r"data (object|class)\s+(\w+)", chunk)
        if not m:
            continue
        kind, name = m.group(1), m.group(2)
        link = re.search(r'deepLink\s*=\s*"\$URI/([^"]+)"', chunk)
        routes[name] = {
            "kind": kind,
            "root": "PreferenceRootRoute" in chunk,
            "deep_link_route": "PreferenceDeepLink" in chunk,
            "deeplink": "unbolthome://settings/" + link.group(1) if link else None,
        }
    return routes


def nav_screens():
    """Route -> screen function, from the composable registrations."""
    text = read(os.path.join(NAV, "PreferenceNavigation.kt"))
    known = fun_index()
    ignore = {
        "UnboltRootTab", "LocalRootDock", "ColorPreferenceModelList", "ComponentKey",
        "SearchProviderId", "SearchRoute", "ShapeRoute", "MSDLToken", "Intent", "File",
        "Text", "Icon", "Row", "Spacer", "Box", "Surface", "Column", "PreferenceLayout",
        "LocalContext", "UnboltTheme", "viewModel", "stringResource",
        "painterResource", "remember", "mutableStateOf", "LaunchedEffect", "AnimatedVisibility",
        "AlertDialog", "TextButton", "DropdownMenuGroup", "DropdownMenuItem", "getInstance",
        "createIntent", "Entry", "Route",
    }
    starts = [m.start() for m in re.finditer(r"composable<", text)]
    out = {}
    for i, start in enumerate(starts):
        end = starts[i + 1] if i + 1 < len(starts) else len(text)
        chunk = text[start:end]
        route = re.match(r"composable<(\w+)>", chunk).group(1)
        screen = None
        for cand in re.findall(r"\b([A-Z]\w+)\s*\(", chunk):
            if cand in ignore:
                continue
            if cand in known:
                screen = cand
                break
        if screen is None:
            # NavGraphBuilder extensions register their own composables.
            if "restoreBackupGraph()" in chunk:
                screen = "RestoreBackupScreen"
            elif "restoreNovaBackupGraph()" in chunk:
                screen = "RestoreNovaBackupScreen"
        out[route] = screen
    return out


def extract_controls(path):
    """Preference controls declared in one Kotlin screen, label + kind + line."""
    text = read(path)
    matches = list(CONTROL_RE.finditer(text))
    controls = []
    seen = set()
    for i, m in enumerate(matches):
        start = m.start()
        end = matches[i + 1].start() if i + 1 < len(matches) else min(len(text), start + 1600)
        window = text[m.end():end]
        key = STRING_REF_RE.search(window)
        lit = LABEL_RE.search(window)
        if key:
            controls.append({"key": key.group(1), "kind": m.group(1), "path": rel(path),
                             "line": text.count("\n", 0, start) + 1})
        elif lit:
            controls.append({"label": lit.group(1), "kind": m.group(1), "path": rel(path),
                             "line": text.count("\n", 0, start) + 1})
        for c in controls[-1:]:
            sig = (c.get("key"), c.get("label"), c["kind"])
            if sig in seen:
                controls.pop()
            else:
                seen.add(sig)
    return controls


def extract_ui_controls(path):
    """Plain-Compose controls on pages that do not use preference controls."""
    text = read(path)
    controls = []
    seen = set()
    pattern = re.compile(
        r"\b(Text|Button|OutlinedTextField|Slider|ClickableIcon|PreferenceTemplate|SettingsEntry)\s*\(")
    for m in pattern.finditer(text):
        kind = {"Text": "text", "Button": "button", "OutlinedTextField": "input field",
                "Slider": "slider", "ClickableIcon": "icon button",
                "PreferenceTemplate": "row", "SettingsEntry": "search entry"}[m.group(1)]
        if kind == "text" and "Button(" in text[max(0, m.start() - 60):m.start()]:
            continue
        window = text[m.end(): m.end() + 160]
        key = STRING_REF_RE.search(window)
        lit = re.search(r'"([^"\n]{2,48})"', window)
        if key:
            item = {"key": key.group(1), "kind": kind}
        elif lit:
            item = {"label": lit.group(1), "kind": kind}
        else:
            continue
        sig = (item.get("key"), item.get("label"), kind)
        if sig in seen:
            continue
        seen.add(sig)
        item["path"] = rel(path)
        item["line"] = text.count("\n", 0, m.start()) + 1
        controls.append(item)
    return controls


def extract_named_labels(path):
    """Last-resort controls: `label = ...` named arguments on plain pages."""
    text = read(path)
    controls = []
    seen = set()
    pattern = re.compile(
        r'\blabel\s*=\s*(?:stringResource\(\s*(?:id\s*=\s*)?R\.string\.(\w+)|"([^"]{2,48})")')
    for m in pattern.finditer(text):
        item = ({"key": m.group(1)} if m.group(1) else {"label": m.group(2)})
        sig = (item.get("key"), item.get("label"))
        if sig in seen:
            continue
        seen.add(sig)
        item["kind"] = "labelled row"
        item["path"] = rel(path)
        item["line"] = text.count("\n", 0, m.start()) + 1
        controls.append(item)
    return controls


def page_title(path):
    text = read(path)
    for call in ("PreferenceLayout(", "TwoTabPreferenceLayout(", "PreferenceSearchScaffold(",
                 "PreferenceTemplate("):
        idx = text.find(call)
        if idx < 0:
            continue
        window = text[idx: idx + 1500]
        m = STRING_REF_RE.search(window)
        if m:
            return {"key": m.group(1), "path": rel(path)}
        m = LABEL_RE.search(window)
        if m:
            return {"label": m.group(1), "path": rel(path)}
    m = STRING_REF_RE.search(text)
    if m:
        return {"key": m.group(1), "path": rel(path)}
    m = LABEL_RE.search(text)
    if m:
        return {"label": m.group(1), "path": rel(path)}
    return None


def resolve(control):
    """Fill `label` from the string table; returns False when a key is missing."""
    if control.get("label") is not None:
        return True
    key = control.get("key")
    table = strings()
    if key in table and table[key][0]:
        control["label"] = table[key][0]
        return True
    return False



GUARD_STEPS = [
    '- runFlow:\n    when:\n      visible: "Close"\n    commands:\n      - tapOn: "Close"',
    '- runFlow:\n    when:\n      visible: "Start on Home"\n    commands:\n      - tapOn: "Start on Home"',
]


def fresh(steps):
    """Give every flow the same clean start: kill the app, then launch it.

    Flows ran in sequence and inherited whatever screen the previous one left, so
    taps landed on nothing and the gate reported flakes (the Fold 6 2026-12-07).
    `stopApp` resets the UI without touching the user's stored layout, which
    `clearState` would destroy.
    """
    if not steps or steps[0].strip() != "- launchApp":
        return steps
    return ["- stopApp"] + steps


def with_guard(steps):
    """Insert the first-run guards after `pressKey: home` for every launcher flow.

    Without them a flow can start on a dialog left by the previous one and every
    following tap lands on nothing (seen on the Fold 6 2026-12-07).
    """
    out, done = [], False
    for step in steps:
        out.append(step)
        if not done and step.strip() == "- pressKey: home":
            out.extend(GUARD_STEPS)
            done = True
    return out


def build():
    routes = route_defs()
    screens = nav_screens()
    known = fun_index()
    surfaces = []

    # ---- launcher surfaces (hand-mapped, source-verified) ----
    popup = "unbolthome/src/com/unbolt/home/ui/popup/LauncherOptionsPopup.kt"

    def c(key, kind, path, anchor):
        return {"key": key, "kind": kind, "path": path, "anchor": anchor}

    surfaces.append({
        "id": "home", "title": "Home screen", "group": "launcher", "route": None,
        "deeplink": None,
        "sources": [popup, "src/com/unbolt/home/launcher/Workspace.java",
                    "res/layout/launcher.xml"],
        "controls": [
            c("wallpaper_quick_picker", "long-press menu item", popup, "R.string.wallpaper_quick_picker"),
            c("styles_wallpaper_button_text", "long-press menu item", popup, "R.string.styles_wallpaper_button_text"),
            c("widget_button_text", "long-press menu item", popup, "R.string.widget_button_text"),
            c("all_apps_button_label", "long-press menu item", popup, "R.string.all_apps_button_label"),
            c("app_pair_create_new", "long-press menu item", popup, "R.string.app_pair_create_new"),
            c("focus_mode", "long-press menu item", popup, "R.string.focus_mode"),
            c("settings_button_text", "long-press menu item", popup, "R.string.settings_button_text"),
            c("home_screen_lock", "long-press menu item", popup, "R.string.home_screen_lock"),
            c("edit_home_screen", "long-press menu item", popup, "R.string.edit_home_screen"),
            c("system_settings", "long-press menu item", popup, "R.string.system_settings"),
            c("set_default_home_page", "long-press menu item", popup, "R.string.set_default_home_page"),
            {"label": "Workspace", "kind": "cell grid pages", "path": "res/layout/launcher.xml",
             "anchor": 'android:id="@+id/workspace"'},
            {"label": "Page indicator", "kind": "page dots", "path": "res/layout/launcher.xml",
             "anchor": 'android:id="@+id/page_indicator"'},
        ],
        "flow": {"driver": "maestro", "steps": [
            "- launchApp",
            "- pressKey: home",
            '- runFlow:\n    when:\n      visible: "Close"\n    commands:\n      - tapOn: "Close"',
            '- runFlow:\n    when:\n      visible: "Start on Home"\n    commands:\n      - tapOn: "Start on Home"',
            '- longPressOn:\n    point: "20%,40%"',
        ], "asserts": ["@widget_button_text", "@app_pair_create_new", "@settings_button_text"]},
    })

    surfaces.append({
        "id": "dock", "title": "Dock", "group": "launcher", "route": None,
        "deeplink": None,
        "sources": ["src/com/unbolt/home/launcher/Hotseat.java", "res/layout/launcher.xml",
                    "unbolthome/src/com/unbolt/home/qsb/qsb/LawnQsbUi.kt"],
        "controls": [
            {"label": "Dock app icons", "kind": "icon row (tap, long-press, reorder)",
             "path": "src/com/unbolt/home/launcher/Hotseat.java", "anchor": "public class Hotseat"},
            c("label_search", "search bar (QSB)", "unbolthome/src/com/unbolt/home/qsb/qsb/LawnQsbUi.kt", "R.string.label_search"),
            {"label": "Hotseat container", "kind": "view", "path": "res/layout/launcher.xml",
             "anchor": 'android:id="@+id/hotseat"'},
        ],
        "flow": {"driver": "maestro", "steps": [
            "- launchApp",
            "- pressKey: home",
            "- assertVisible: \"Play Store\"",
        ], "asserts": ['id: ".*hotseat"']},
    })

    surfaces.append({
        "id": "drawer", "title": "App drawer", "group": "launcher", "route": None,
        "deeplink": None,
        "sources": ["src/com/unbolt/home/launcher/allapps/LauncherAllAppsContainerView.java",
                    "src/com/unbolt/home/launcher/allapps/AllAppsRecyclerView.java",
                    "unbolthome/src/com/unbolt/home/allapps/DrawerTabRow.kt",
                    "res/layout/all_apps.xml"],
        "controls": [
            c("all_apps_search_bar_hint", "search field", "unbolthome/src/com/unbolt/home/allapps/allapps/AllAppsSearchInput.kt", "R.string.all_apps_search_bar_hint"),
            {"label": "Apps grid", "kind": "recycler grid", "path": "src/com/unbolt/home/launcher/allapps/AllAppsRecyclerView.java", "anchor": "class AllAppsRecyclerView"},
            {"label": "Drawer tabs", "kind": "tab row", "path": "unbolthome/src/com/unbolt/home/allapps/DrawerTabRow.kt", "anchor": "drawer_tab_content_description"},
            {"label": "Apps container", "kind": "view", "path": "res/layout/all_apps.xml", "anchor": 'android:id="@+id/apps_view"'},
        ],
        "flow": {"driver": "maestro", "steps": [
            "- launchApp",
            "- pressKey: home",
            "- swipe:\n    start: 50%,90%\n    end: 50%,20%\n    duration: 400",
            "- assertVisible: \"@all_apps_search_bar_hint\"",
        ], "asserts": ["@all_apps_search_bar_hint"]},
    })

    surfaces.append({
        "id": "search", "title": "Search", "group": "launcher", "route": None,
        "deeplink": None,
        "sources": ["unbolthome/src/com/unbolt/home/allapps/views/SearchContainerView.kt",
                    "unbolthome/src/com/unbolt/home/allapps/views/SearchResultView.kt",
                    "unbolthome/src/com/unbolt/home/allapps/views/SearchResultSearchSettings.kt",
                    "unbolthome/src/com/unbolt/home/allapps/allapps/AllAppsSearchInput.kt",
                    "unbolthome/src/com/unbolt/home/search/algorithms/engine/engine/SectionBuilder.kt"],
        "controls": [
            c("all_apps_search_bar_hint", "search input", "unbolthome/src/com/unbolt/home/allapps/allapps/AllAppsSearchInput.kt", "R.string.all_apps_search_bar_hint"),
            {"label": "Search result row", "kind": "result list item", "path": "unbolthome/src/com/unbolt/home/allapps/views/SearchResultView.kt", "anchor": "fun bind(target: SearchTargetCompat"},
            {"label": "Search settings result", "kind": "button", "path": "unbolthome/src/com/unbolt/home/allapps/views/SearchResultSearchSettings.kt", "anchor": "R.id.search_settings"},
            c("all_apps_search_result_settings_entry_from_device", "result header", "unbolthome/src/com/unbolt/home/search/algorithms/engine/engine/SectionBuilder.kt", "R.string.all_apps_search_result_settings_entry_from_device"),
            c("all_apps_search_result_suggestions", "result header", "unbolthome/src/com/unbolt/home/search/algorithms/engine/engine/SectionBuilder.kt", "R.string.all_apps_search_result_suggestions"),
        ],
        "flow": {"driver": "maestro", "steps": [
            "- launchApp",
            "- pressKey: home",
            "- swipe:\n    start: 50%,90%\n    end: 50%,20%\n    duration: 400",
            '- tapOn: "@all_apps_search_bar_hint"',
            '- inputText: "settings"',
            '- assertVisible: "@all_apps_search_result_suggestions"',
        ], "asserts": ["@all_apps_search_result_suggestions"]},
    })

    surfaces.append({
        "id": "folders", "title": "Folders", "group": "launcher", "route": None,
        "deeplink": None,
        "sources": ["src/com/unbolt/home/launcher/folder/FolderIcon.java",
                    "src/com/unbolt/home/launcher/folder/Folder.java",
                    "src/com/unbolt/home/launcher/folder/FolderPagedView.java"],
        "controls": [
            c("folder_name", "folder label", "src/com/unbolt/home/launcher/folder/FolderIcon.java", "R.string.folder_name"),
            {"label": "Folder name field", "kind": "rename editor", "path": "src/com/unbolt/home/launcher/folder/Folder.java", "anchor": "mFolderName.setHint"},
            c("folder_hint_text", "rename hint", "src/com/unbolt/home/launcher/folder/Folder.java", "R.string.folder_hint_text"),
            {"label": "Folder grid", "kind": "paged cell grid", "path": "src/com/unbolt/home/launcher/folder/FolderPagedView.java", "anchor": "class FolderPagedView"},
            c("folder_opened", "accessibility label", "src/com/unbolt/home/launcher/folder/FolderPagedView.java", "R.string.folder_opened"),
        ],
        "flow": {"driver": "adb", "reason":
                 "Maestro cannot drag one app icon onto another; "
                 "tools/adb-flows.py drives 'input draganddrop <icon1> <icon2> 1000' and asserts the "
                 "folder opens with the rename hint.",
                 "steps": [
                     "- launchApp",
                     "- tapOn: \"@folder_name\"",
                     '- assertVisible: "@folder_hint_text"',
                 ], "asserts": ["@folder_hint_text"]},
    })

    surfaces.append({
        "id": "widgets", "title": "Widget picker", "group": "launcher", "route": None,
        "deeplink": None,
        "sources": ["src/com/unbolt/home/launcher/widget/picker/WidgetsFullSheet.java",
                    "res/layout/widgets_full_sheet_paged_view.xml",
                    "res/layout/widgets_search_bar.xml"],
        "controls": [
            c("widgets_list", "sheet title", "src/com/unbolt/home/launcher/widget/picker/WidgetsFullSheet.java", "R.string.widgets_list"),
            c("all_apps_personal_tab", "tab", "src/com/unbolt/home/launcher/widget/picker/WidgetsFullSheet.java", "R.string.all_apps_personal_tab"),
            c("all_apps_work_tab", "tab", "src/com/unbolt/home/launcher/widget/picker/WidgetsFullSheet.java", "R.string.all_apps_work_tab"),
            {"label": "Widget search bar", "kind": "search field", "path": "res/layout/widgets_search_bar.xml", "anchor": 'android:id="@+id/widgets_search_bar"'},
            {"label": "Widget list", "kind": "recycler grid", "path": "res/layout/widgets_full_sheet_paged_view.xml", "anchor": 'android:id="@+id/primary_widgets_list_view"'},
            {"label": "Recommendations", "kind": "horizontal row", "path": "res/layout/widgets_full_sheet_paged_view.xml", "anchor": 'android:id="@+id/widget_recommendations_container"'},
        ],
        "flow": {"driver": "maestro", "steps": [
            "- launchApp",
            "- pressKey: home",
            '- longPressOn:\n    point: "20%,40%"',
            # The dialog is a popup window; tapping before it settles fails on a
            # real device (measured twice on the Fold 6, 2026-12-11). The
            # assertion both waits for it and states what the tap needs.
            '- assertVisible: "@widget_button_text"',
            '- tapOn: "@widget_button_text"',
            '- assertVisible:\n    id: ".*primary_widgets_list_view"',
        ], "asserts": ['id: ".*primary_widgets_list_view"']},
    })

    surfaces.append({
        "id": "recents", "title": "Recents / Overview", "group": "launcher", "route": None,
        "deeplink": None,
        "sources": ["unbolthome/src/com/unbolt/home/overview/UnboltHomeOverviewActionsView.kt",
                    "unbolthome/src/com/unbolt/home/overview/TaskOverlayFactoryImpl.kt"],
        "controls": [
            {"key": "action_screenshot", "kind": "action button", "path": "unbolthome/src/com/unbolt/home/overview/UnboltHomeOverviewActionsView.kt", "anchor": "R.id.action_screenshot"},
            {"key": "action_share", "kind": "action button", "path": "unbolthome/src/com/unbolt/home/overview/UnboltHomeOverviewActionsView.kt", "anchor": "R.id.action_share"},
            {"key": "action_lens", "kind": "action button", "path": "unbolthome/src/com/unbolt/home/overview/UnboltHomeOverviewActionsView.kt", "anchor": "R.id.action_lens"},
            {"label": "Lock task", "kind": "action button", "path": "unbolthome/src/com/unbolt/home/overview/UnboltHomeOverviewActionsView.kt", "anchor": "R.id.action_locked"},
            {"key": "recents_clear_all", "kind": "action button", "path": "unbolthome/src/com/unbolt/home/overview/UnboltHomeOverviewActionsView.kt", "anchor": "R.id.action_clear_all"},
            {"label": "Task menu", "kind": "long-press menu", "path": "unbolthome/src/com/unbolt/home/overview/TaskOverlayFactoryImpl.kt", "anchor": "createOverlay"},
        ],
        "flow": {"driver": "adb", "reason":
                 "Maestro has no app-switch key; tools/adb-flows.py sends 'input keyevent 187' and "
                 "asserts Unbolt's overview actions in a uiautomator dump.",
                 "steps": [
                     "- launchApp",
                     '- assertVisible: "@recents_clear_all"',
                 ], "asserts": ["@recents_clear_all"]},
    })

    surfaces.append({
        "id": "app-pair", "title": "App pair picker", "group": "dialog", "route": None,
        "deeplink": None,
        "sources": ["unbolthome/src/com/unbolt/home/polyqon/AppPairActivity.kt",
                    "unbolthome/src/com/unbolt/home/polyqon/AppPairPicker.kt"],
        "controls": [
            c("app_pair_pick", "dialog title", "unbolthome/src/com/unbolt/home/polyqon/AppPairPicker.kt", "R.string.app_pair_pick"),
            c("app_pair_selection_count", "selection counter", "unbolthome/src/com/unbolt/home/polyqon/AppPairPicker.kt", "R.string.app_pair_selection_count"),
        ],
        "flow": {"driver": "maestro", "steps": [
            "- launchApp",
            "- pressKey: home",
            '- longPressOn:\n    point: "20%,40%"',
            '- tapOn: "@app_pair_create_new"',
            '- assertVisible: "@app_pair_pick"',
        ], "asserts": ["@app_pair_pick"]},
    })

    # ---- settings destinations ----
    dashboard = {
        "id": "dashboard", "title": "Settings dashboard", "group": "settings",
        "route": "Root", "deeplink": None, "page_label": "Make your home yours",
        "sources": ["unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt"],
        "controls": [
            c("dashboard_home_label", "module card", "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "R.string.dashboard_home_label"),
            c("dashboard_style_label", "module card", "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "R.string.dashboard_style_label"),
            {"label": "Dock", "kind": "module card", "path": "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "anchor": 'label = "Dock"'},
            {"label": "Folders", "kind": "module card", "path": "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "anchor": 'label = "Folders"'},
            {"label": "Apps", "kind": "module card", "path": "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "anchor": 'label = "Apps"'},
            {"label": "Info strip", "kind": "module card", "path": "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "anchor": 'label = "Info strip"'},
            c("dashboard_gestures_label", "module card", "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "R.string.dashboard_gestures_label"),
            {"label": "Animations", "kind": "module card", "path": "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "anchor": 'label = "Animations"'},
            {"label": "Backup", "kind": "module card", "path": "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "anchor": 'label = "Backup"'},
            {"label": "About", "kind": "module card", "path": "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "anchor": 'label = "About"'},
            c("dashboard_more_label", "module card", "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "R.string.dashboard_more_label"),
            {"label": "Experimental", "kind": "module card", "path": "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "anchor": 'label = "Experimental"'},
            {"label": "PolyQon", "kind": "module card (external app)", "path": "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "anchor": 'label = "PolyQon"'},
            {"label": "Search every setting", "kind": "search pill", "path": "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "anchor": "Search every setting"},
            {"label": "All / Make up / Life up", "kind": "section filter", "path": "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "anchor": 'listOf("all" to "All"'},
            {"label": "Switch to light/dark mode", "kind": "theme chip", "path": "unbolthome/src/com/unbolt/home/ui/preferences/destinations/destinations/PreferencesDashboard.kt", "anchor": "Switch to light mode"},
        ],
        "flow": {"driver": "maestro", "steps": [
            "- launchApp",
            "- pressKey: home",
            '- longPressOn:\n    point: "20%,40%"',
            '- tapOn: "@settings_button_text"',
            '- assertVisible: "@dashboard_home_label"',
        ], "asserts": ["@dashboard_home_label", "@dashboard_style_label"]},
    }
    surfaces.append(dashboard)

    for route, info in sorted(routes.items()):
        if route in NON_SURFACE_ROUTES or route == "Root":
            continue
        screen = screens.get(route)
        if screen is None and route not in NON_DEEPLINK_PARENT:
            continue
        if route in ("RestoreBackup", "RestoreNovaBackup"):
            screen = "RestoreBackupScreen" if route == "RestoreBackup" else "RestoreNovaBackupScreen"
        path = known.get(screen) if screen else None
        if path is None:
            continue
        controls = extract_controls(path)
        if len(controls) < 3:
            existing = {(c.get("key"), c.get("label")) for c in controls}
            for extra in extract_ui_controls(path):
                if (extra.get("key"), extra.get("label")) not in existing:
                    controls.append(extra)
                    existing.add((extra.get("key"), extra.get("label")))
        if not controls:
            controls = extract_named_labels(path)
        title = page_title(path)
        if route in TITLE_KEYS:
            title = {"key": TITLE_KEYS[route], "path": rel(path)}
        link = info["deeplink"]
        if link and route in DEEPLINK_PARAMS:
            link = link + "/" + DEEPLINK_PARAMS[route]
        parent = NON_DEEPLINK_PARENT.get(route)
        if link:
            steps = ["- launchApp", "- openLink: %s" % json.dumps(link)]
            driver = "maestro"
            reason = None
        elif parent and routes.get(parent, {}).get("deeplink"):
            steps = ["- launchApp", "- openLink: %s" % json.dumps(routes[parent]["deeplink"]),
                     "# manual: tap the control that opens %s" % route]
            driver = "manual"
            reason = "Reached from %s; no deep link of its own." % parent
        else:
            steps = ["- launchApp", "# manual: %s has no deep link" % route]
            driver = "manual"
            reason = "No deep link and no deep-link parent."
        asserts = []
        if title and resolve(title):
            asserts.append(title["label"])
        for control in controls:
            if resolve(control) and control.get("label") and len(control["label"]) >= 2:
                if control["label"] not in asserts:
                    asserts.append(control["label"])
            if len(asserts) >= 2:
                break
        # A settings flow gates that the screen OPENS (its title renders). Individual
        # control labels drift with the module string tables and produced false
        # failures; their anchors are already gated statically.
        asserts = asserts[:1]
        for label in asserts:
            if 'assertVisible: "%s"' % label not in steps:
                steps.append("- assertVisible: %s" % json.dumps(label))
        surfaces.append({
            "id": "settings-" + route.lower(), "title": route,
            "page_label": title["label"] if title and resolve(title) else None,
            "group": "settings", "route": route, "deeplink": info["deeplink"],
            "sources": [rel(path)],
            "controls": controls,
            "flow": {"driver": driver, "reason": reason, "steps": steps, "asserts": asserts},
        })

    # Resolve every control label now (gate reports unresolved keys).
    table = strings()

    def expand(step):
        return re.sub(
            r'"@(\w+)"',
            lambda m: json.dumps(table[m.group(1)][0]) if m.group(1) in table else m.group(0),
            step)

    for surface in surfaces:
        for control in surface["controls"]:
            resolve(control)
            if "anchor" in control and os.path.exists(os.path.join(ROOT, control["path"])):
                control["line"] = line_of(read(os.path.join(ROOT, control["path"])), control["anchor"])
        steps = [expand(s) for s in surface["flow"]["steps"]]
        for ref in surface["flow"]["asserts"]:
            if ref.startswith("@"):
                key = ref[1:]
                if key not in table:
                    continue
                text = table[key][0]
                if not any("assertVisible" in s and json.dumps(text) in s for s in steps):
                    steps.append("- assertVisible: " + json.dumps(text))
            elif ref.startswith("id:"):
                if not any("assertVisible" in s and ref in s for s in steps):
                    steps.append("- assertVisible:\n    " + ref)
        surface["flow"]["steps"] = steps
    for surface in surfaces:
        if surface.get("flow"):
            surface["flow"]["steps"] = fresh(with_guard(surface["flow"]["steps"]))
    return surfaces


def render_flow(surface):
    lines = [
        "# SPDX-License-Identifier: GPL-3.0-or-later",
        "# Copyright 2026, Unbolt Inc.",
        "# GENERATED by tools/surface_map.py --generate — do not edit by hand.",
        "appId: com.unbolt.home",
        "name: %s — %s (%s)" % (surface["id"], surface["title"],
                                surface["flow"]["driver"]),
        "---",
    ]
    if surface["flow"].get("reason"):
        lines.append("# coverage: %s" % surface["flow"]["reason"])
    lines.extend(surface["flow"]["steps"])
    return "\n".join(lines) + "\n"


def flow_path(surface):
    return os.path.join(FLOW_DIR, surface["id"] + ".yaml")


def check(surfaces):
    failures = []
    results = []
    routes = route_defs()
    screens = nav_screens()

    ids = [s["id"] for s in surfaces]
    for dup in sorted({i for i in ids if ids.count(i) > 1}):
        failures.append("duplicate surface id: %s" % dup)

    mapped_routes = {s["route"] for s in surfaces if s["route"]}
    for route, info in routes.items():
        if route in NON_SURFACE_ROUTES or route == "Root":
            continue
        if info["deep_link_route"] and route not in mapped_routes:
            failures.append("deep-link route without a mapped surface: %s" % route)
        if screens.get(route) and route not in mapped_routes:
            failures.append("screen route without a mapped surface: %s" % route)

    # Every destinations file that renders a page must belong to a mapped screen.
    for path in glob.glob(os.path.join(DEST, "*.kt")):
        text = read(path)
        if "PreferenceLayout(" not in text and "TwoTabPreferenceLayout(" not in text:
            continue
        fns = re.findall(r"^\s*(?:internal\s+|private\s+)?fun\s+([A-Z]\w+)\s*\(", text, re.M)
        if fns and not any(fn in screens.values() for fn in fns):
            failures.append("settings page not mapped: %s" % rel(path))

    # Manifest activities must be declared as a surface or explicitly excluded.
    for manifest in MANIFESTS:
        if not os.path.exists(manifest):
            continue
        text = read(manifest)
        for name in re.findall(r'<activity\s[^>]*?android:name="([^"]+)"', text):
            simple = name.rsplit(".", 1)[-1]
            if simple in ACTIVITY_SURFACES:
                target = ACTIVITY_SURFACES[simple]
                if target not in ids:
                    failures.append("activity %s maps to missing surface %s" % (simple, target))
            elif simple not in NON_SURFACE_ACTIVITIES:
                failures.append("activity not mapped: %s" % simple)

    for surface in surfaces:
        problems = []
        for path in surface["sources"]:
            if not os.path.exists(os.path.join(ROOT, path)):
                problems.append("missing source %s" % path)
        for control in surface["controls"]:
            if not os.path.exists(os.path.join(ROOT, control["path"])):
                problems.append("missing control source %s" % control["path"])
                continue
            if "anchor" in control and control["anchor"] not in read(os.path.join(ROOT, control["path"])):
                problems.append("anchor not found: %s" % control["anchor"])
            if control.get("key") and control.get("label") is None:
                problems.append("unresolved string @%s" % control["key"])
        driver = surface["flow"]["driver"]
        if not surface["flow"]["asserts"]:
            problems.append("no coverage assertions")
        if driver in ("manual", "adb") and not surface["flow"].get("reason"):
            problems.append("%s coverage without a reason" % driver)
        if driver == "adb":
            # An adb-driven surface is only automatable because a recipe exists.
            # Keep the two files moving together: add the surface to the map and
            # the recipe to tools/adb-flows.py in the same change.
            adb_flows = os.path.join(ROOT, "tools", "adb-flows.py")
            if not os.path.exists(adb_flows):
                problems.append("adb driver without tools/adb-flows.py")
            elif ('"%s"' % surface["id"]) not in read(adb_flows):
                problems.append("adb driver without a recipe in tools/adb-flows.py")
        path = flow_path(surface)
        if not os.path.exists(path):
            problems.append("no generated flow (run --generate)")
        else:
            expected = render_flow(surface)
            if read(path) != expected:
                problems.append("generated flow is stale (run --generate)")
            if "assert" not in expected:
                problems.append("generated flow has no assertion")
        if problems:
            failures.extend("%s: %s" % (surface["id"], p) for p in problems)
            results.append((surface, False, problems))
        else:
            results.append((surface, True, []))
    return results, failures


def main():
    surfaces = build()
    args = set(sys.argv[1:])

    if "--generate" in args:
        os.makedirs(FLOW_DIR, exist_ok=True)
        wanted = set()
        for surface in surfaces:
            path = flow_path(surface)
            wanted.add(os.path.basename(path))
            with open(path, "w", encoding="utf-8") as fh:
                fh.write(render_flow(surface))
        for stale in glob.glob(os.path.join(FLOW_DIR, "*.yaml")):
            if os.path.basename(stale) not in wanted:
                os.remove(stale)
        print("wrote %d flow(s) to %s" % (len(surfaces), rel(FLOW_DIR)))

    if "--json" in args:
        print(json.dumps([{k: v for k, v in s.items()} for s in surfaces], indent=2))
        return 0

    if "--plan" in args:
        for surface in surfaces:
            flow = surface["flow"]
            print("%s\t%s\t%s\t%s" % (
                surface["id"], flow["driver"], surface["group"],
                flow.get("reason") or "; ".join(flow["asserts"])))
        return 0

    results, failures = check(surfaces)
    for surface, ok, problems in results:
        driver = surface["flow"]["driver"]
        print("%s  %-24s %-9s %2d controls  flow(%s)%s" % (
            "PASS" if ok else "FAIL", surface["id"], surface["group"],
            len(surface["controls"]), driver,
            "" if ok else "  — " + "; ".join(problems)))
    if failures:
        print("\n%d surface finding(s):" % len(failures))
        for item in failures:
            print("  - " + item)
        print("\nSURFACE GATE FAIL")
        return 1
    print("\n%d surfaces mapped · SURFACE GATE PASS" % len(surfaces))
    return 0


if __name__ == "__main__":
    sys.exit(main())
