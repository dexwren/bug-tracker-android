package com.example.bugtracker.ui

import android.database.sqlite.SQLiteException
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.bugtracker.ServiceLocator
import com.example.bugtracker.data.local.Priority
import com.example.bugtracker.data.repository.IssueRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface EditorState {
    data object Editing : EditorState
    data object Saving : EditorState
    data class Saved(val localId: String) : EditorState
    data class Error(val message: String) : EditorState
}

/**
 * The ViewModel itself survives rotation. The draft text lives in SavedStateHandle,
 * so it also survives the system killing the process while the app is in the background.
 */
class IssueEditorViewModel(
    private val handle: SavedStateHandle,
    private val repository: IssueRepository
) : ViewModel() {

    val title: StateFlow<String> = handle.getStateFlow(KEY_TITLE, "")
    val description: StateFlow<String> = handle.getStateFlow(KEY_DESC, "")
    val priority: StateFlow<String> = handle.getStateFlow(KEY_PRIORITY, Priority.MEDIUM.name)

    private val _state = MutableStateFlow<EditorState>(EditorState.Editing)
    val state: StateFlow<EditorState> = _state.asStateFlow()

    fun onTitleChanged(value: String) { handle[KEY_TITLE] = value }
    fun onDescriptionChanged(value: String) { handle[KEY_DESC] = value }
    fun onPriorityChanged(value: Priority) { handle[KEY_PRIORITY] = value.name }

    fun submit() {
        if (_state.value == EditorState.Saving) return          // ignore double taps
        if (title.value.isBlank()) {
            _state.value = EditorState.Error("Title is required"); return
        }
        _state.value = EditorState.Saving
        viewModelScope.launch {
            try {
                // Saved to Room immediately; the network part is WorkManager's job.
                val id = repository.createIssue(
                    title.value, description.value, Priority.valueOf(priority.value)
                )
                clearDraft()
                _state.value = EditorState.Saved(id)
            } catch (e: SQLiteException) {
                _state.value = EditorState.Error("Could not save on this device. Your draft is kept.")
            }
        }
    }

    private fun clearDraft() {
        handle.remove<String>(KEY_TITLE); handle.remove<String>(KEY_DESC)
        handle.remove<String>(KEY_PRIORITY)
    }

    companion object {
        /** Use with: val vm: IssueEditorViewModel by viewModels { IssueEditorViewModel.Factory } */
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                IssueEditorViewModel(createSavedStateHandle(), ServiceLocator.repository(app))
            }
        }
        private const val KEY_TITLE = "draft_title"
        private const val KEY_DESC = "draft_description"
        private const val KEY_PRIORITY = "draft_priority"
    }
}
