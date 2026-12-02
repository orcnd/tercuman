package com.orcun.tercuman

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * "Büyük göster" (#5): one translation full screen, white on black, as large as fits, in its own direction, for
 * showing to a driver or shop keeper at arm's length. Tap the text to close; ⇅ turns it for someone across a table.
 */
object BigView {
    fun show(activity: Activity, text: String, lang: Lang, onReplay: (() -> Unit)? = null) {
        val dialog = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val big = TextView(activity).apply {
            this.text = text
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            // First strong letter of each paragraph decides, so a card can mix Arabic and Latin lines.
            textDirection = if (lang.rtl && !text.contains('\n')) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_FIRST_STRONG
            setAutoSizeTextTypeUniformWithConfiguration(12, 140, 2, android.util.TypedValue.COMPLEX_UNIT_SP)
            setPadding(48, 48, 48, 48)
            setOnClickListener { dialog.dismiss() }
        }
        val bar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(Button(activity).apply { this.text = "⇅"; setOnClickListener { big.rotation = if (big.rotation == 0f) 180f else 0f } })
            if (onReplay != null) addView(Button(activity).apply { this.text = if (lang == Lang.TR) "🔊 Tekrar" else if (lang.rtl) "🔊 إعادة" else "🔊 Repeat"; setOnClickListener { onReplay() } })
            addView(Button(activity).apply { this.text = "✕"; setOnClickListener { dialog.dismiss() } })
        }
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            addView(big, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(bar)
        }
        dialog.setContentView(root)
        dialog.show()
    }
}
