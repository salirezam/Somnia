package com.salirezam.somnia.ui.state

/**
 * Lightweight, high-frequency playback progress state updated 4x/second (250ms) so active
 * audio/text highlighting does not force full-tree recompositions of the entire UI state.
 */
data class PlaybackProgress(
    val elapsedMs: Long = 0L,
    val totalDurationMs: Long = 600_000L,
    val elapsedSeconds: Int = 0,
    val totalDurationSeconds: Int = 600
) {
    val fraction: Float
        get() = if (totalDurationMs > 0L) {
            (elapsedMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}
