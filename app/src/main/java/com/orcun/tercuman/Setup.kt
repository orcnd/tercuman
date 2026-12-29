package com.orcun.tercuman

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What is missing before the app can work offline, and the one-time download that fixes it. */
class Setup(
    private val models: ModelStore,
    private val translation: TranslationChain,
    private val speaker: Speaker,
    private val voice: VoiceOutput,
) {
    data class Missing(val models: Boolean, val translation: Boolean, val voices: List<Lang>) {
        val isEmpty get() = !models && !translation && voices.isEmpty()

        /** Turkish description of each missing part, for the status line. */
        fun describe(): List<String> = buildList {
            if (models) add("konuşma ve ses modelleri (~660 MB)")
            if (translation) add("çeviri paketleri (~90 MB)")
            if (voices.isNotEmpty()) add("ses paketi: " + voices.joinToString { it.trName })
        }
    }

    var running = false
        private set

    /** Google voices only matter when the Google voice is chosen; the neural voice is part of the models. */
    private fun missingVoices() =
        if (voice.mode == VoiceOutput.Mode.GOOGLE) Lang.entries.filter { speaker.offlineVoice(it) == null } else emptyList()

    suspend fun missing() = Missing(!models.isReady(), !translation.isReady(), missingVoices())

    /**
     * Downloads whatever is missing. [status] gets Turkish progress text (on any thread); [openVoiceInstall] is
     * called when the system voice data has to be installed by hand. Throws on download errors.
     */
    suspend fun run(status: (String) -> Unit, openVoiceInstall: () -> Unit) {
        if (running) return
        running = true
        try {
            if (!models.isReady()) {
                withContext(Dispatchers.IO) { models.download { pct -> status("Konuşma ve ses modelleri indiriliyor… %$pct") } }
            }
            if (!translation.isReady()) {
                status("Çeviri paketleri indiriliyor…")
                translation.download()
            }
            val voices = missingVoices()
            if (voices.isNotEmpty()) {
                status("Ses ayarlarında şu sesleri indir, sonra geri dön: " + voices.joinToString { it.trName })
                openVoiceInstall()
            }
        } finally {
            running = false
        }
    }
}
