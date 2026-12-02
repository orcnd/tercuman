package com.orcun.tercuman

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.ScrollView
import android.widget.TextView

/** One half of the split screen's running log: small grey labels, large bold translations, mixed text direction. */
class Transcript(private val view: TextView, private val scroll: ScrollView, private val mutedColor: Int) {

    /** Size from the layout, in pixels; [scale] multiplies it. */
    private val baseSize = view.textSize

    /** Text size choice from Guide.sizes (1 = layout size). */
    var scale = 1f
        set(value) { field = value; view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, baseSize * value) }

    /** The newest translation on this half, for "Büyük göster". */
    var lastTranslation: Pair<Lang, String>? = null
        private set

    /** The newest recognised sentence on this half, for "✎ Düzelt". */
    var lastHeard: Pair<Lang, String>? = null
        private set

    fun append(lang: Lang, text: String, kind: Conversation.Kind) {
        if (kind == Conversation.Kind.TRANSLATED) lastTranslation = lang to text
        if (kind == Conversation.Kind.HEARD) lastHeard = lang to text
        val sb = SpannableStringBuilder(view.text)
        if (sb.isNotEmpty()) sb.append("\n\n")
        // An invisible direction mark makes Arabic lines run right-to-left and English left-to-right in one view.
        sb.append(if (lang.rtl) "‏" else "‎")
        val start = sb.length
        sb.append(label(lang, kind))
        sb.setSpan(ForegroundColorSpan(mutedColor), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(RelativeSizeSpan(0.7f), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val textStart = sb.length
        sb.append(text)
        if (kind == Conversation.Kind.TRANSLATED || kind == Conversation.Kind.PRICE) {
            sb.setSpan(StyleSpan(Typeface.BOLD), textStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(RelativeSizeSpan(if (kind == Conversation.Kind.PRICE) 1.5f else 1.25f), textStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        view.text = sb
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    fun clear() { view.text = ""; lastTranslation = null; lastHeard = null }

    companion object {
        /** Label in the language of the half it appears on. */
        fun label(lang: Lang, kind: Conversation.Kind): String = when (lang) {
            Lang.TR -> when (kind) {
                Conversation.Kind.HEARD -> "🎤 duyulan  "; Conversation.Kind.TYPED -> "✍️ yazılan  "; Conversation.Kind.TRANSLATED -> "↪ çeviri  "; Conversation.Kind.PRICE -> ""
            }
            Lang.AR -> when (kind) {
                Conversation.Kind.HEARD -> "🎤 مسموع  "; Conversation.Kind.TYPED -> "✍️ مكتوب  "; Conversation.Kind.TRANSLATED -> "↪ ترجمة  "; Conversation.Kind.PRICE -> ""
            }
            Lang.EN -> when (kind) {
                Conversation.Kind.HEARD -> "🎤 heard  "; Conversation.Kind.TYPED -> "✍️ typed  "; Conversation.Kind.TRANSLATED -> "↪ translation  "; Conversation.Kind.PRICE -> ""
            }
        }
    }
}
