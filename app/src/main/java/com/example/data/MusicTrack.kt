package com.example.data

import android.content.Context
import android.content.SharedPreferences

enum class MusicCategory(val label: String) {
    MARVEL("Marvel"),
    DESAMOR("Desamor")
}

data class MusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val sourceLabel: String,
    val emotion: String,
    val note: String,
    val lyricHint: String? = null,
    val category: MusicCategory,
    val isFeatured: Boolean = false
)

object MarvelSoundtrackCatalog {
    val tracks: List<MusicTrack> = listOf(
        MusicTrack(
            id = "california_los_vaguens",
            title = "California",
            artist = "Los Vaguens",
            sourceLabel = "Desamor · Club de Oro",
            emotion = QuoteEmotion.OLVIDO.label,
            note = "Retoma el eco melancólico del Poema 20 de Pablo Neruda para recordar cuánto pesa intentar olvidar a alguien cuando el cariño duró un suspiro.",
            lyricHint = "«Amor, es tan corto el cariño / pero mi amor es tan largo el olvido…»",
            category = MusicCategory.DESAMOR,
            isFeatured = true
        ),
        MusicTrack(
            id = "creep_acoustic_radiohead",
            title = "Creep (Acoustic)",
            artist = "Radiohead",
            sourceLabel = "Guardianes de la Galaxia Vol. 3",
            emotion = QuoteEmotion.HERIDA.label,
            note = "Abre la película acompañando la soledad y las heridas invisibles de Rocket; perfecta para las noches en que sientes que no encajas después de perder a alguien.",
            category = MusicCategory.MARVEL
        ),
        MusicTrack(
            id = "father_and_son_cat_stevens",
            title = "Father and Son",
            artist = "Cat Stevens",
            sourceLabel = "Guardianes de la Galaxia Vol. 2",
            emotion = QuoteEmotion.DESPEDIDA.label,
            note = "Suena en la despedida de Yondu y Peter. Un recordatorio sereno de lo tarde que a veces entendemos el amor de quienes estuvieron allí todo el tiempo.",
            category = MusicCategory.MARVEL
        ),
        MusicTrack(
            id = "lift_me_up_rihanna",
            title = "Lift Me Up",
            artist = "Rihanna",
            sourceLabel = "Black Panther: Wakanda Forever",
            emotion = QuoteEmotion.ACEPTACION.label,
            note = "Un homenaje íntimo al duelo y la memoria. Invita a sostener el dolor con ternura mientras aprendes a seguir caminando con quien ya no está.",
            category = MusicCategory.MARVEL
        ),
        MusicTrack(
            id = "real_hero_alan_silvestri",
            title = "The Real Hero",
            artist = "Alan Silvestri",
            sourceLabel = "Avengers: Endgame",
            emotion = QuoteEmotion.SILENCIO.label,
            note = "Tema instrumental del cierre y despedida más emotiva de la saga. Ideal para leer frases en silencio cuando sobran las palabras.",
            category = MusicCategory.MARVEL
        ),
        MusicTrack(
            id = "time_in_a_bottle_jim_croce",
            title = "Time in a Bottle",
            artist = "Jim Croce",
            sourceLabel = "X-Men: Días del futuro pasado",
            emotion = QuoteEmotion.NOSTALGIA.label,
            note = "Más allá de la escena en cámara lenta, habla del deseo imposible de guardar el tiempo junto a quien amas antes de que cambie todo.",
            category = MusicCategory.MARVEL
        ),
        MusicTrack(
            id = "hurt_johnny_cash",
            title = "Hurt",
            artist = "Johnny Cash",
            sourceLabel = "Logan (tráiler oficial)",
            emotion = QuoteEmotion.HERIDA.label,
            note = "Cruda, honesta y devastadora. Encaja con el peso del pasado, las cicatrices que quedan y el precio de recordar demasiado.",
            category = MusicCategory.MARVEL
        ),
        MusicTrack(
            id = "the_chain_fleetwood_mac",
            title = "The Chain",
            artist = "Fleetwood Mac",
            sourceLabel = "Guardianes de la Galaxia Vol. 2",
            emotion = QuoteEmotion.HERIDA.label,
            note = "Una canción sobre vínculos que se tensan hasta romperse, pero cuyo eco sigue resonando incluso cuando ya elegiste alejarte.",
            category = MusicCategory.MARVEL
        ),
        MusicTrack(
            id = "fooled_around_elvin_bishop",
            title = "Fooled Around and Fell in Love",
            artist = "Elvin Bishop",
            sourceLabel = "Guardianes de la Galaxia",
            emotion = QuoteEmotion.NOSTALGIA.label,
            note = "Nostalgia cálida para recordar cómo se siente bajar la guardia sin darse cuenta y enamorarse justo cuando jurabas no volver a hacerlo.",
            category = MusicCategory.MARVEL
        ),
        MusicTrack(
            id = "brandy_looking_glass",
            title = "Brandy (You're a Fine Girl)",
            artist = "Looking Glass",
            sourceLabel = "Guardianes de la Galaxia Vol. 2",
            emotion = QuoteEmotion.DESPEDIDA.label,
            note = "La historia de alguien que ama de verdad, pero cuyo destino siempre le impide quedarse en el mismo puerto.",
            category = MusicCategory.MARVEL
        ),
        MusicTrack(
            id = "i_will_always_love_you_whitney",
            title = "I Will Always Love You",
            artist = "Whitney Houston",
            sourceLabel = "Spider-Man: Lejos de casa",
            emotion = QuoteEmotion.ACEPTACION.label,
            note = "Una de las baladas más conocidas sobre soltar con gratitud cuando sabes que el camino de dos personas ya debe separarse.",
            category = MusicCategory.MARVEL
        ),
        MusicTrack(
            id = "dog_days_florence",
            title = "Dog Days Are Over",
            artist = "Florence + The Machine",
            sourceLabel = "Guardianes de la Galaxia Vol. 3",
            emotion = QuoteEmotion.ACEPTACION.label,
            note = "Para el instante exacto en que decides dejar atrás la tristeza pesada y creer que después de la tormenta sí vuelve la calma.",
            category = MusicCategory.MARVEL
        )
    )
}

class MusicPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readFavoriteIds(): Set<String> =
        prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    fun toggleFavorite(trackId: String): Set<String> {
        val updated = readFavoriteIds().toMutableSet()
        if (!updated.add(trackId)) {
            updated.remove(trackId)
        }
        prefs.edit().putStringSet(KEY_FAVORITES, updated).apply()
        return updated.toSet()
    }

    companion object {
        private const val PREFS_NAME = "ecos_music_prefs"
        private const val KEY_FAVORITES = "favorite_track_ids"
    }
}
