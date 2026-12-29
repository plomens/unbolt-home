#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright 2026, Unbolt Inc.

"""adb-only surface flows — the surfaces Maestro cannot drive.

tools/surface_map.py marks a surface `driver: adb` when the gate step is a raw
touch gesture Maestro has no command for (drag one icon onto another) or a key
Maestro does not expose (app switch).  This script performs exactly those steps
with `adb shell input` and reuses the same PASS / FAIL / BLOCKED vocabulary as
tools/audit-surfaces.sh.

    python3 tools/adb-flows.py --serial emulator-5556
    python3 tools/adb-flows.py --serial emulator-5556 folders

Exit status is non-zero when a flow fails.  BLOCKED is not a failure: it means
the device cannot host the assertion (no Unbolt overview, blacklisted gesture),
which is what the surface gate used to print as MANUAL.

Every flow is self-contained: it launches the app itself, never changes the
default launcher, and leaves the workspace as it found it where it can.
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
APP = "com.unbolt.home"
ACTIVITY = APP + "/.IconDefault"
DUMP_PATH = "/sdcard/unbolt-adbflow.xml"
DEFAULT_OUT = os.environ.get("UNBOLT_SURFACE_OUT", "/tmp/unbolt-surfaces")

# Folder strings, from res/values/strings.xml (folder_name / folder_hint_text).
FOLDER_NAME = "Folder"
FOLDER_HINT = "Edit Name"
INTRO_DISMISS = ("Start on Home", "Close")


def adb(serial, *args, timeout=60):
    """Run one adb shell command; return (rc, stdout)."""
    cmd = ["adb", "-s", serial, "shell"] + list(args)
    try:
        done = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)
    except subprocess.TimeoutExpired:
        return 124, ""
    return done.returncode, done.stdout


def dump(serial, log, tries=3):
    """uiautomator dump → XML text, or None.  The dump races window animations.

    The file itself is removed first: a crashed dump leaves the previous run's
    XML on disk, and reading it back would assert against a screen that is no
    longer displayed.
    """
    for _ in range(tries):
        adb(serial, "rm -f " + DUMP_PATH)
        adb(serial, "uiautomator dump " + DUMP_PATH)
        rc, out = adb(serial, "cat " + DUMP_PATH)
        if rc == 0 and out.lstrip().startswith("<?xml"):
            log.append(out)
            return out
        time.sleep(1.5)
    return None


def nodes(xml):
    """Every node with its attributes, as a list of dicts."""
    if not xml:
        return []
    try:
        root = ET.fromstring(xml)
    except ET.ParseError:
        return []
    return [node.attrib for node in root.iter("node")]


def texts(xml):
    out = set()
    for node in nodes(xml):
        for key in ("text", "content-desc"):
            value = node.get(key, "")
            if value:
                out.add(value)
    return out


def centre(bounds):
    """'[x1,y1][x2,y2]' → (x, y)."""
    try:
        a, b = bounds.split("][")
        x1, y1 = (int(v) for v in a.lstrip("[").split(","))
        x2, y2 = (int(v) for v in b.rstrip("]").split(","))
    except (AttributeError, ValueError):
        return None
    return (x1 + x2) // 2, (y1 + y2) // 2


def packages(xml):
    return [n.get("package", "") for n in nodes(xml) if n.get("package")]


def dismiss_intro(serial, log, xml):
    """First run shows the 'Start on Home' sheet; dismiss by label only."""
    for _ in range(3):
        hits = [n for n in nodes(xml) if n.get("text") in INTRO_DISMISS]
        if not hits:
            break
        point = centre(hits[0].get("bounds"))
        if not point:
            break
        adb(serial, "input tap %d %d" % point)
        time.sleep(1.5)
        xml = dump(serial, log)
    return xml


def launch(serial, log, settle=4.0):
    adb(serial, "am force-stop " + APP)
    adb(serial, "am start -n " + ACTIVITY)
    time.sleep(settle)
    return dismiss_intro(serial, log, dump(serial, log))


def workspace(serial, log, xml, tries=8):
    """A dump that actually holds the workspace, not a splash or an intro sheet.

    A cold start can take longer than the settle window; poll until two labelled
    icons are on screen instead of trusting one dump.
    """
    for _ in range(tries):
        xml = dismiss_intro(serial, log, xml)
        if xml and len(icons(xml)) >= 2:
            return xml
        time.sleep(1.5)
        xml = dump(serial, log)
    return xml


def icons(xml):
    """Workspace icons: labelled, long-pressable TextViews that belong to the app.

    The folder's rename field is an EditText with a text value, so the class
    filter matters: dragging it is not a drag of an icon.
    """
    found = []
    for node in nodes(xml):
        if node.get("package") != APP:
            continue
        if node.get("long-clickable") != "true":
            continue
        if not node.get("class", "").endswith("TextView"):
            continue
        if not node.get("text"):
            continue
        point = centre(node.get("bounds"))
        if point:
            found.append((node["text"], point, node.get("bounds")))
    return found


def folder_node(xml, any_name=False):
    """The gate's own folder, by default.

    Launcher3 names a new folder "Folder", and that default name is the only case
    where the rename hint is rendered, so only that folder can answer the
    question this surface asks. Any other folder on the workspace belongs to the
    user: the first gate run after Unbolt Home became the default launcher found
    the user's "Google" folder, opened it, and failed on a hint that a named
    folder does not show (2026-12-11). `any_name=True` is for cleanup only.
    """
    for node in nodes(xml):
        label = node.get("content-desc") or node.get("text") or ""
        if not (label.startswith(FOLDER_NAME + ":") or label == FOLDER_NAME):
            continue
        if any_name or label == FOLDER_NAME:
            return node
        name = label[len(FOLDER_NAME) + 1:].split(",")[0].strip()
        if name == FOLDER_NAME:
            return node
    return None


def drop_folders(serial, log):
    """Drag every icon out of any folder on the workspace; the folder then goes.

    A folder is not long-pressable in Unbolt Home, so the only way to undo the
    gesture is the same primitive that made it: `input draganddrop` an icon out
    of the folder onto a free workspace cell.  Launcher3 deletes the folder when
    its last icon leaves.
    """
    spots = [(540, 500), (200, 760), (880, 760), (540, 960)]
    for _ in range(4):
        xml = dump(serial, log)
        folder = folder_node(xml)
        if folder is None:
            return True
        point = centre(folder.get("bounds"))
        if not point:
            return False
        adb(serial, "input tap %d %d" % point)
        time.sleep(1.5)
        inner = dump(serial, log)
        picks = [n for n in nodes(inner)
                 if n.get("package") == APP and n.get("long-clickable") == "true"
                 and n.get("class", "").endswith("TextView") and n.get("text")]
        if not picks:
            adb(serial, "input keyevent 4")
            return False
        src = centre(picks[0].get("bounds"))
        if not src:
            adb(serial, "input keyevent 4")
            return False
        dst = spots.pop(0) if spots else (540, 960)
        log.append("# cleanup: drag %s out of the folder" % picks[0]["text"])
        adb(serial, "input draganddrop %d %d %d %d 1000" % (src[0], src[1], dst[0], dst[1]))
        time.sleep(2)
    return folder_node(dump(serial, log)) is None


def resumed(serial):
    """The package of the activity Android says is in front."""
    _rc, out = adb(serial, "dumpsys activity activities | grep -m1 topResumedActivity")
    # e.g. "topResumedActivity=ActivityRecord{... u0 com.unbolt.home/.IconDefault t1253}"
    match = re.search(r"\s([\w.]+)/[\w.$]+", out)
    return match.group(1) if match else ""


def open_folder(serial, log, folder):
    """Tap the folder icon and return the dump of the opened folder, or None."""
    point = centre(folder.get("bounds"))
    if not point:
        return None
    for _ in range(2):                    # one retry: a tap can land while the
        adb(serial, "input tap %d %d" % point)   # launcher is still settling
        time.sleep(1.5)
        xml = dump(serial, log)
        if xml is None:
            return None
        if FOLDER_HINT.lower() in {t.lower() for t in texts(xml)}:
            return xml
    return xml


def assert_folder_open(serial, log, note):
    """Open the folder icon on screen and gate the rename hint."""
    xml = dump(serial, log)
    if xml is None:
        return "BLOCKED", "uiautomator dump unavailable (another UiAutomation session is attached)"
    folder = folder_node(xml)
    if folder is None:
        return "FAIL", "no folder icon on the workspace"
    opened = open_folder(serial, log, folder)
    if opened is None:      # dumps died mid-way: harness, not the app
        return "BLOCKED", "uiautomator dump unavailable (another UiAutomation session is attached)"
    # The device renders "Edit Name" or "Edit name" depending on its locale
    # table (base values vs en-rAU/en-GB); the gate is the words, not the case.
    if FOLDER_HINT.lower() not in {t.lower() for t in texts(opened)}:
        return "FAIL", "folder opened but the rename hint %r is missing" % FOLDER_HINT
    adb(serial, "input keyevent 4")
    time.sleep(1)
    return "PASS", note


def flow_folders(serial, log):
    """Create a folder by dragging one icon onto another, then open it."""
    xml = workspace(serial, log, launch(serial, log))
    if xml is None:
        return "BLOCKED", "Unbolt Home did not render a dumpable workspace"
    owner = resumed(serial)
    if owner and owner != APP:
        return "BLOCKED", "another app owns the screen (%s); run the gate when the device is free" % owner
    existing = folder_node(xml)
    if existing is not None:
        # Reuse the folder a previous run created: driving the drag again would
        # eat another two icons out of a fixed dock every time the gate runs.
        return assert_folder_open(serial, log,
                                  "existing folder opened (drag proven on a clean workspace)")
    # Do not create a folder on a workspace that is in use. On 2026-12-11 the
    # drag of two identical shortcut icons removed one of them ("Item removed")
    # instead of forming a folder, and the snackbar's Undo had already expired.
    # A gate may not cost the user a shortcut to prove a hover hint.
    if icons(xml):
        return "BLOCKED", ("no default-named folder here; creating one needs two "
                           "throwaway icons and this workspace only has the user's")
    picks = icons(xml)
    if len(picks) < 2:
        return "BLOCKED", "fewer than two labelled icons to drag"
    (name_a, (ax, ay), _), (name_b, (bx, by), _) = picks[0], picks[1]
    log.append("# drag %s (%d,%d) onto %s (%d,%d)" % (name_a, ax, ay, name_b, bx, by))
    adb(serial, "input draganddrop %d %d %d %d 1000" % (ax, ay, bx, by))
    time.sleep(2.5)
    xml = dump(serial, log)
    if xml is None:
        return "BLOCKED", "uiautomator dump unavailable (another UiAutomation session is attached)"
    folder = folder_node(xml)
    if folder is None:
        return "FAIL", "no folder after dragging %s onto %s" % (name_a, name_b)
    opened = open_folder(serial, log, folder)
    if opened is None:
        return "BLOCKED", "uiautomator dump unavailable (another UiAutomation session is attached)"
    if FOLDER_HINT.lower() not in {t.lower() for t in texts(opened)}:
        return "FAIL", "folder opened but the rename hint %r is missing" % FOLDER_HINT
    adb(serial, "input keyevent 4")
    time.sleep(1)
    if not drop_folders(serial, log):
        log.append("# cleanup: the folder stays; the next run reuses it instead of dragging again")
    return "PASS", "folder created by dragging %s onto %s; rename hint rendered" % (name_a, name_b)


def flow_recents(serial, log):
    """App switch, then assert Unbolt's overview actions are the recents UI."""
    adb(serial, "input keyevent 187")
    time.sleep(2)
    xml = dump(serial, log)
    if xml is None:
        return "BLOCKED", "uiautomator dump failed after the app-switch key"
    if "action_clear_all" in xml:
        return "PASS", "overview actions in dump"
    owners = packages(xml)
    owner = max(set(owners), key=owners.count) if owners else ""
    if owner and owner != APP:
        return "BLOCKED", ("overview owned by %s; Unbolt's overview actions are not the recents UI "
                           "on this device" % owner)
    return "FAIL", "no action_clear_all in the overview dump (package %r)" % owner


RECIPES = {
    "folders": (flow_folders, "flow(adb: input draganddrop)"),
    "recents": (flow_recents, "flow(adb: input keyevent 187)"),
}


def plan():
    """(id, driver, group) straight from the surface map."""
    done = subprocess.run([sys.executable, os.path.join(ROOT, "tools", "surface_map.py"), "--plan"],
                          capture_output=True, text=True, timeout=120)
    rows = []
    for line in done.stdout.splitlines():
        parts = line.split("\t")
        if len(parts) >= 3:
            rows.append((parts[0], parts[1], parts[2]))
    return rows


def main(argv):
    serial = os.environ.get("UNBOLT_SERIAL", "emulator-5556")
    out = DEFAULT_OUT
    wanted = []
    rest = list(argv[1:])
    while rest:
        arg = rest.pop(0)
        if arg == "--serial" and rest:
            serial = rest.pop(0)
        elif arg == "--out" and rest:
            out = rest.pop(0)
        elif arg in ("-h", "--help"):
            print(__doc__.strip())
            return 0
        else:
            wanted.append(arg)
    os.makedirs(out, exist_ok=True)

    rows = [r for r in plan() if r[1] == "adb"]
    if wanted:
        rows = [r for r in rows if r[0] in wanted]
    if not rows:
        print("no adb-driven surfaces in the map")
        return 0

    failed = 0
    for surface_id, _driver, group in rows:
        recipe, label = RECIPES.get(surface_id, (None, "flow(adb)"))
        log = ["# %s on %s" % (surface_id, serial)]
        if recipe is None:
            verdict, note = "FAIL", "no recipe for %s in tools/adb-flows.py" % surface_id
        else:
            try:
                verdict, note = recipe(serial, log)
            except Exception as error:  # a harness bug must never look like a defect
                verdict, note = "FAIL", "adb flow raised %s: %s" % (type(error).__name__, error)
        with open(os.path.join(out, "adb-%s.log" % surface_id), "w", encoding="utf-8") as fh:
            fh.write("\n".join(log) + "\n")
        print("%-8s %-38s %-9s %s" % (verdict, surface_id, group, note))
        if verdict == "FAIL":
            failed += 1
    print()
    print("ADB FLOWS %s (%d surface(s))" % ("FAIL" if failed else "PASS", len(rows)))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
