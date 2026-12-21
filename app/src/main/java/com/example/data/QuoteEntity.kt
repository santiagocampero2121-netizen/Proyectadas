package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "quotes")
data class QuoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val text: String,
    val reflection: String,
    val question: String,
    val emotion: String,
    val isFavorite: Boolean = false,
    val isAiGenerated: Boolean = false,
    val personalNote: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

enum class QuoteEmotion(val label: String) {
    SILENCIO("Silencio"),
    NOSTALGIA("Nostalgia"),
    DESPEDIDA("Despedida"),
    OLVIDO("Olvido"),
    HERIDA("Herida"),
    ACEPTACION("Aceptación")
}

enum class WidgetTheme(val key: String) {
    NIGHT("night"),
    ASH("ash");

    companion object {
        fun fromKey(key: String?): WidgetTheme =
            entries.firstOrNull { it.key == key } ?: NIGHT
    }
}
