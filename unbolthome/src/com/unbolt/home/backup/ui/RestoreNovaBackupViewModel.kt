// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.backup.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.unbolt.home.backup.NovaBackupConverter
import com.unbolt.home.backup.NovaBackupConverter.NovaBackupInfo
import com.unbolt.home.backup.NovaBackupConverter.NovaImportSummary
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

internal class RestoreNovaBackupViewModel(
    application: Application,
) : AndroidViewModel(application) {

    sealed interface Event {
        data object RestoreSuccess : Event
        data object RestoreError : Event
    }

    sealed interface State {
        data class Success(
            val info: NovaBackupInfo,
            val isRestoring: Boolean = false,
            /** Non-null once the import finished; shown as the restore result summary. */
            val summary: NovaImportSummary? = null,
        ) : State

        data object Loading : State

        data object Error : State
    }

    private var initialized = false
    private lateinit var converter: NovaBackupConverter

    private val _state = MutableStateFlow<State>(State.Loading)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun init(backupUri: Uri) {
        if (initialized) return
        initialized = true
        converter = NovaBackupConverter(getApplication(), backupUri)

        viewModelScope.launch {
            try {
                val info = converter.parseInfo()
                _state.value = State.Success(info)
            } catch (t: Throwable) {
                Log.e("RestoreNovaBackupViewModel", "failed to parse Nova backup", t)
                _state.value = State.Error
            }
        }
    }

    fun restore() {
        val state = _state.value as? State.Success ?: return
        if (state.isRestoring) return

        viewModelScope.launch {
            _state.value = state.copy(isRestoring = true)
            try {
                val summary = converter.convertAndRestore(state.info)
                // Keep the result on screen; the launcher is restarted from the result UI so
                // the summary is not lost when the process is killed.
                _state.value = state.copy(isRestoring = false, summary = summary)
                _events.send(Event.RestoreSuccess)
            } catch (t: Throwable) {
                Log.e("RestoreNovaBackup", "failed to restore Nova backup", t)
                _state.value = state.copy(isRestoring = false)
                _events.send(Event.RestoreError)
            }
        }
    }
}
