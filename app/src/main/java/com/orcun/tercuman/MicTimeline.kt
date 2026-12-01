package com.orcun.tercuman

/**
 * Diagnostics for issue #24 (first word lost). Counts audio dropped while the mic was muted and how soon after the
 * mic reopened the VAD heard speech. Speech detected within [CLIP_MS] of reopening was most likely already going on
 * while the mic was closed, so its start is missing. Pure; fed from the listener thread.
 */
class MicTimeline(private val sampleRate: Int) {

    data class Report(val droppedMs: Long, val onsetAfterOpenMs: Long?, val likelyClipped: Boolean)

    private var droppedSamples = 0L
    private var lastDroppedMs = 0L
    private var sinceOpen = 0L
    private var firstAfterOpen = false
    private var onsetMs: Long? = null

    /** A window was thrown away because the mic was muted. */
    fun dropped(samples: Int) { droppedSamples += samples }

    /** The mic was (re)opened: listening started or the phone stopped speaking. */
    fun reopened() {
        lastDroppedMs = droppedSamples * 1000 / sampleRate
        droppedSamples = 0
        sinceOpen = 0
        firstAfterOpen = true
        onsetMs = null
    }

    /** A window was given to the VAD; [speech] is the VAD's state after it. */
    fun fed(samples: Int, speech: Boolean) {
        // Onset = start of the first window the VAD marked as speech.
        if (speech && firstAfterOpen && onsetMs == null) onsetMs = sinceOpen * 1000 / sampleRate
        sinceOpen += samples
    }

    /** Called for each utterance the VAD emits. */
    fun utterance(): Report {
        val onset = if (firstAfterOpen) onsetMs else null
        val r = Report(
            droppedMs = if (firstAfterOpen) lastDroppedMs else 0,
            onsetAfterOpenMs = onset,
            likelyClipped = onset != null && onset <= CLIP_MS,
        )
        firstAfterOpen = false
        lastDroppedMs = 0
        return r
    }

    companion object { const val CLIP_MS = 200L }
}
