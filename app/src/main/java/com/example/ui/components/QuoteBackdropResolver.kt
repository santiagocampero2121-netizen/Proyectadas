package com.example.ui.components

import androidx.annotation.DrawableRes
import com.example.R
import com.example.data.QuoteEntity

object QuoteBackdropResolver {
    @DrawableRes
    fun resolveForEmotion(emotion: String, quoteId: Long = 0L): Int {
        val normalized = emotion.trim().lowercase()
        return when {
            "silencio" in normalized || "despedida" in normalized -> R.drawable.img_bg_visor
            "herida" in normalized || "nostalgia" in normalized -> R.drawable.img_bg_scarlet
            "olvido" in normalized || "aceptación" in normalized || "aceptacion" in normalized -> R.drawable.img_bg_night_sentinel
            else -> when ((quoteId % 3L).toInt()) {
                0 -> R.drawable.img_bg_visor
                1 -> R.drawable.img_bg_scarlet
                else -> R.drawable.img_bg_night_sentinel
            }
        }
    }

    @DrawableRes
    fun resolve(quote: QuoteEntity): Int = resolveForEmotion(quote.emotion, quote.id)
}
