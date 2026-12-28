package com.ziadev.morpho.ui.player

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One saved file resolved to something the player can open.
 *
 * The shape is LOADERS' own PlayableMedia, kept as it is so the player that came from LOADERS
 * needs no changes. The fields LOADERS fills from its download records (taskId, thumbnailUrl,
 * subtitles next to the file) are filled here from the finished conversion instead.
 */
data class PlayableMedia(
    val taskId: String,
    val uri: String,
    val title: String,
    val container: String,
    val isAudioOnly: Boolean,
    val thumbnailUrl: String? = null,
    val subtitleUris: List<String> = emptyList(),
)

sealed interface PlayerUiState {
    data object Loading : PlayerUiState
    data class Ready(val media: PlayableMedia) : PlayerUiState
    data object Missing : PlayerUiState
    data object NotFound : PlayerUiState
}

/**
 * LOADERS' PlayerViewModel resolves a finished download; morpho's has the file already, so it
 * hands the player the uri it was given. The state machine is the same, which is what the
 * player screen reads.
 */
class PlayerViewModel : ViewModel() {

    private val state = MutableStateFlow<PlayerUiState>(PlayerUiState.Loading)
    val uiState: StateFlow<PlayerUiState> = state.asStateFlow()

    private var loadedKey: String? = null

    /**
     * The screen asks for a task id; morpho already knows the file, so this only confirms the
     * state that [prepare] put in place and never replaces it with a lookup that would fail.
     */
    fun load(taskId: String) {
        if (state.value is PlayerUiState.Ready) return
        if (loadedKey == null) state.value = PlayerUiState.NotFound
    }

    /** LOADERS' retry hook: morpho already holds the file, so there is nothing to look up again. */
    fun reload() = Unit

    fun prepare(uri: String, title: String, container: String, isAudioOnly: Boolean) {
        val key = "$uri|$title"
        if (loadedKey == key && state.value is PlayerUiState.Ready) return
        loadedKey = key
        if (uri.isBlank()) {
            state.value = PlayerUiState.Missing
            return
        }
        state.value = PlayerUiState.Ready(
            PlayableMedia(
                taskId = title,
                uri = uri,
                title = title,
                container = container,
                isAudioOnly = isAudioOnly,
            ),
        )
    }
}

/** LOADERS' helper: the Activity behind a Context, for window and orientation work. */
fun android.content.Context.findActivity(): android.app.Activity? {
    var context = this
    while (context is android.content.ContextWrapper) {
        if (context is android.app.Activity) return context
        context = context.baseContext
    }
    return null
}
