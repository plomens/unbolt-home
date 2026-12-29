// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.os.Build
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CheckedTextView
import android.widget.ListView
import android.widget.Toast
import com.unbolt.home.launcher.R
import java.util.UUID

/**
 * Two-app picker that pins a shortcut to the home screen. The shortcut opens
 * both apps; split screen is requested when the platform supports it, otherwise
 * the launcher copies says so.
 */
object AppPairPicker {
    fun show(context: Context, editing: AppPair? = null) {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcherIntent, 0)
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }
            .toList()
        if (apps.size < 2) {
            showError(context, R.string.app_pair_not_enough_apps)
            return
        }

        val shortcutManager = context.getSystemService(ShortcutManager::class.java)
        if (shortcutManager == null || !shortcutManager.isRequestPinShortcutSupported) {
            showError(context, R.string.app_pair_pinning_unsupported)
            return
        }

        val selection = AppPairSelection()
        if (editing != null) {
            val first = apps.indexOfFirst { it.activityInfo.packageName == editing.first }
            val second = apps.indexOfFirst { it.activityInfo.packageName == editing.second }
            if (first < 0 || second < 0) {
                showError(context, R.string.app_pair_app_missing)
                return
            }
            selection.toggle(first, true)
            selection.toggle(second, true)
        }

        val labels = apps.map { it.loadLabel(pm).toString() }.toTypedArray()
        val checked = BooleanArray(apps.size) { it in selection.indices }
        var dialog: AlertDialog? = null

        fun selectionMessage(): String = context.getString(R.string.app_pair_selection_count, selection.count, 2)

        fun updateUi() {
            val current = dialog ?: return
            current.findViewById<android.widget.TextView>(android.R.id.message)
                ?.text = selectionMessage()
            current.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = selection.isValid
        }

        // A plain multi-choice dialog lets the framework tick a third row before
        // the listener can reject it. This adapter owns the tick state, so the
        // checkboxes and the saved pair always agree.
        val adapter = object : BaseAdapter() {
            override fun getCount(): Int = apps.size

            override fun getItem(position: Int): Any = labels[position]

            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = (
                    convertView
                        ?: LayoutInflater.from(context)
                            .inflate(android.R.layout.simple_list_item_multiple_choice, parent, false)
                    )
                    as CheckedTextView
                view.text = labels[position]
                view.isChecked = checked[position]
                return view
            }
        }

        // An uncapped list grows the dialog past the screen and the dialog's
        // button panel collapses to zero height, which left the picker with no
        // reachable Create/Cancel on a 360x640dp screen. Cap the list instead:
        // it scrolls, and the buttons keep their space at every size.
        val listHeight = (context.resources.displayMetrics.heightPixels * 0.42f).toInt()
        val listView = ListView(context).apply {
            this.adapter = adapter
            setOnItemClickListener { _, _, position, _ ->
                if (checked[position]) {
                    selection.toggle(position, false)
                } else {
                    val result = selection.toggle(position, true)
                    if (result is AppPairSelection.Toggle.Rejected) {
                        Toast.makeText(context, R.string.app_pair_only_two, Toast.LENGTH_SHORT).show()
                        return@setOnItemClickListener
                    }
                }
                checked[position] = position in selection.indices
                adapter.notifyDataSetChanged()
                updateUi()
            }
        }

        val builder = AlertDialog.Builder(context)
            .setTitle(
                if (editing == null) R.string.app_pair_pick else R.string.app_pair_edit_title,
            )
            .setMessage(selectionMessage())
            .setView(
                android.widget.FrameLayout(context).apply {
                    addView(
                        listView,
                        android.widget.FrameLayout.LayoutParams(
                            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                            listHeight,
                        ),
                    )
                },
            )
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.app_pair_create, null)

        val created = builder.create()
        dialog = created
        created.setOnShowListener {
            updateUi()
            created.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (!selection.isValid) {
                    updateUi()
                    return@setOnClickListener
                }
                val picked = selection.indices.map { apps[it] }
                when (val result = pin(context, shortcutManager, picked, editing)) {
                    is PinResult.Failure -> {
                        created.dismiss()
                        showError(context, result.messageRes)
                    }

                    PinResult.Requested -> {
                        Toast.makeText(
                            context,
                            R.string.app_pair_pin_prompt,
                            Toast.LENGTH_LONG,
                        ).show()
                        created.dismiss()
                    }
                }
            }
        }
        created.show()
    }

    private fun pin(
        context: Context,
        shortcutManager: ShortcutManager,
        picked: List<ResolveInfo>,
        editing: AppPair?,
    ): PinResult {
        val first = picked[0].activityInfo.packageName
        val second = picked[1].activityInfo.packageName
        val pm = context.packageManager
        val label = picked.joinToString(" + ") { it.loadLabel(pm).toString() }
        val id = "app_pair_${UUID.randomUUID()}"
        // ShortcutInfo.Builder.setIntent() rejects an intent without an action, so
        // the shortcut target must carry one (this crashed on create until the
        // picker's buttons became reachable).
        val target = Intent(context, AppPairActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .putExtra(AppPairActivity.EXTRA_FIRST, first)
            .putExtra(AppPairActivity.EXTRA_SECOND, second)
            .putExtra(AppPairActivity.EXTRA_LABEL, label)
        val shortcut = ShortcutInfo.Builder(context, id)
            .setShortLabel(label.take(24))
            .setLongLabel(label)
            .setIcon(Icon.createWithBitmap(compositeIcon(context, picked)))
            .setIntent(target)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) setLongLived(true)
            }
            .build()

        val callback = Intent(context, AppPairPinReceiver::class.java)
            .putExtra(AppPairPinReceiver.EXTRA_ID, id)
            .putExtra(AppPairPinReceiver.EXTRA_FIRST, first)
            .putExtra(AppPairPinReceiver.EXTRA_SECOND, second)
            .putExtra(AppPairPinReceiver.EXTRA_LABEL, label)
            .putExtra(AppPairPinReceiver.EXTRA_REPLACE_ID, editing?.id)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            callback,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return if (shortcutManager.requestPinShortcut(shortcut, pendingIntent.intentSender)) {
            PinResult.Requested
        } else {
            PinResult.Failure(R.string.app_pair_pin_failed)
        }
    }

    private fun compositeIcon(context: Context, apps: List<ResolveInfo>): Bitmap {
        val size = 144
        val gap = 6
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pm = context.packageManager
        val half = (size - gap) / 2
        apps.take(2).forEachIndexed { index, app ->
            val drawable = app.loadIcon(pm)
            val left = if (index == 0) 0 else half + gap
            drawable.setBounds(left, 0, left + half, size)
            drawable.draw(canvas)
        }
        return bitmap
    }

    private fun showError(context: Context, messageRes: Int) {
        AlertDialog.Builder(context)
            .setTitle(R.string.app_pair_settings)
            .setMessage(messageRes)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private sealed interface PinResult {
        data object Requested : PinResult
        data class Failure(val messageRes: Int) : PinResult
    }
}
