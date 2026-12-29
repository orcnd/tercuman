package com.orcun.tercuman

/**
 * One-tap answers for the other person (bottom half): they tap, the Turkish meaning is shown and read to the owner.
 * No recognition, no translation, so they work instantly and in any noise. Pure.
 */
object QuickReplies {

    data class Reply(val ar: String, val en: String, val tr: String) {
        fun label(lang: Lang) = if (lang == Lang.AR) ar else en
    }

    val all = listOf(
        Reply("نعم", "Yes", "Evet."),
        Reply("لا", "No", "Hayır."),
        Reply("حسنًا", "OK", "Tamam."),
        Reply("لحظة من فضلك", "One moment", "Bir dakika lütfen."),
        Reply("لا أعرف", "I don't know", "Bilmiyorum."),
        Reply("غير متوفر", "Not available", "Yok, elimizde kalmadı."),
        Reply("اتبعني", "Follow me", "Beni takip edin."),
        Reply("شكرًا", "Thank you", "Teşekkür ederim."),
    )

    /** Title of the price pad in the other person's language. */
    fun pricePadTitle(lang: Lang) = if (lang == Lang.AR) "🔢 اكتب السعر بالدرهم" else "🔢 Type the price in dirhams"

    /** What the owner hears and reads for a typed price. */
    fun priceForOwner(amount: Double) = "Fiyat: ${Numbers.format(amount)} dirhem."

    /** What the other person sees on their half for a typed price. */
    fun priceForPartner(amount: Double, lang: Lang) =
        if (lang == Lang.AR) "السعر: ${Numbers.format(amount)} درهم" else "Price: ${Numbers.format(amount)} AED"
}
