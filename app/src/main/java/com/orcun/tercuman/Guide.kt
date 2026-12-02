package com.orcun.tercuman

/** First-run guide and the text size choices. Pure. */
object Guide {

    const val TITLE = "Tercüman nasıl kullanılır?"

    val steps = listOf(
        "1. İlk seferde 'Hazırla' ile modelleri indirin (internet gerekir). Sonra her şey internetsiz çalışır.",
        "2. Konuşan kişinin tuşuna basılı tutun: kırmızı 🎤 Türkçe sizin, yeşil olan karşı tarafın. Bitince bırakın.",
        "3. Çeviri karşı tarafın yarısında yazılır ve sesli okunur. ⛶ ile tam ekran gösterin, 🔊 ile tekrar okutun.",
        "4. Telefon konuşurken tuşa basarsanız susar, sizi dinler.",
        "5. 📖 hazır cümleler. ⇅ masada karşılıklı otururken Türkçe yarıyı ters çevirir.",
        "6. ⋯ menüsü: taksi için adres kartı, son duyulanı düzelt, konuşmayı paylaş veya temizle, dirhem kuru, yazı boyutu, güneş modu, kendini sına.",
    )

    val text get() = steps.joinToString("\n\n")

    /** Text size choices for both halves: label and scale on top of the layout's sizes. */
    val sizes = listOf("Küçük" to 0.85f, "Normal" to 1.0f, "Büyük" to 1.25f, "Çok büyük" to 1.5f)

    /** The choice closest to [scale], so an old or odd stored value still shows a sensible selection. */
    fun sizeIndex(scale: Float): Int = sizes.indices.minByOrNull { kotlin.math.abs(sizes[it].second - scale) } ?: 1
}
