package com.orcun.tercuman

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}

/**
 * On-device translation between Turkish and Arabic/English with Google ML Kit. Arabic output is MSA.
 * Proprietary: it must stay out of the F-Droid flavour (see references/distribution.md).
 */
class MlKitEngine : TranslationEngine {
    override val name = "mlkit"

    private fun mlkit(l: Lang) = when (l) {
        Lang.TR -> TranslateLanguage.TURKISH
        Lang.AR -> TranslateLanguage.ARABIC
        Lang.EN -> TranslateLanguage.ENGLISH
    }

    private val clients = HashMap<Pair<Lang, Lang>, com.google.mlkit.nl.translate.Translator>()

    private fun client(from: Lang, to: Lang) = clients.getOrPut(from to to) {
        Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(mlkit(from)).setTargetLanguage(mlkit(to)).build())
    }

    private val pairs = listOf(Lang.TR to Lang.AR, Lang.AR to Lang.TR, Lang.TR to Lang.EN, Lang.EN to Lang.TR)

    override suspend fun isReady(): Boolean {
        val downloaded = RemoteModelManager.getInstance()
            .getDownloadedModels(TranslateRemoteModel::class.java).await()
            .map { it.language }.toSet()
        // English is built into ML Kit and may not be listed as a downloaded model.
        return listOf(Lang.TR, Lang.AR).all { mlkit(it) in downloaded }
    }

    /** Needs internet once (about 30 MB per language). */
    override suspend fun download() {
        val any = DownloadConditions.Builder().build()
        for ((f, t) in pairs) client(f, t).downloadModelIfNeeded(any).await()
    }

    override suspend fun translate(text: String, from: Lang, to: Lang): String = client(from, to).translate(text).await()

    override fun close() = clients.values.forEach { it.close() }
}
