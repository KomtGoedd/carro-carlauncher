package nl.carroautomotive.launcher.media

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Wat er via CarPlay/Android Auto speelt, uit de mediamelding van ZLink/CPLink — voor als die app
 * geen volledige mediasessie met titels aan Android doorgeeft.
 */
object ProjectionMeta {
    data class Meta(val pkg: String, val title: String, val artist: String, val art: ImageBitmap?, val playing: Boolean)

    @Volatile var current: Meta? = null
        private set
    var onChange: (() -> Unit)? = null

    fun update(m: Meta?) {
        if (m == current) return
        current = m
        onChange?.invoke()
    }
}
