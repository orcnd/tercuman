package com.orcun.tercuman

/** "ℹ Hakkında": what runs on the phone, under which licence, and what never leaves it. Pure. */
object About {

    data class Part(val name: String, val role: String, val licence: String, val free: Boolean)

    /** Keep in step with the README licence table. */
    val parts = listOf(
        Part("Whisper small", "konuşmayı yazıya döker (TR, AR, EN)", "MIT", true),
        Part("Moonshine base ar", "Arapçayı yazıya döker", "Moonshine Community, ticari olmayan", false),
        Part("Silero VAD", "kayıtta konuşma var mı bakar", "MIT", true),
        Part("GTCRN", "gürültü filtresi", "MIT", true),
        Part("ML Kit", "çeviri", "Google koşulları, kapalı kaynak", false),
        Part("Supertonic 3", "doğal ses", "kod MIT, ağırlıklar inceleniyor", false),
        Part("sherpa-onnx", "modelleri telefonda çalıştırır", "Apache 2.0", true),
    )

    fun text(versionName: String): String = buildString {
        appendLine("Tercüman $versionName")
        appendLine("Çevrimdışı Türkçe ⇄ Arapça / İngilizce sesli çevirmen. Kod MIT lisanslı, açık kaynak.")
        appendLine()
        appendLine("Konuşma sırasında hiçbir şey telefondan çıkmaz. İnternet sadece ilk kurulumda modelleri indirmek için kullanılır. Konuşma geçmişi yalnızca telefonda durur, siz paylaşmadıkça kimseye gitmez.")
        appendLine()
        for (p in parts) appendLine("• ${p.name}: ${p.role}. Lisans: ${p.licence}${if (p.free) "" else " (özgür değil)"}")
        appendLine()
        append("github.com/orcnd/tercuman")
    }
}
