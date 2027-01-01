package com.brahmadeo.supertonic.tts.ui.art

import android.content.Context
import androidx.compose.ui.graphics.Path
import com.brahmadeo.supertonic.tts.ui.MedalArt
import com.brahmadeo.supertonic.tts.utils.Achievements

/** The figures of the medals' set (game-icons.net) as paths to draw with, in a field of 512 × 512; each is read once. */
internal object Glyphs {
    private val made = HashMap<String, Path>()
    fun path(c: Context, name: String): Path {
        synchronized(made) { made[name]?.let { return it } }
        Achievements.prepare(c)
        val p = parse(MedalArt.outlineOf(name) ?: MedalArt.outlineOf("uncertainty") ?: ""); synchronized(made) { made[name] = p }; return p
    }
    /** The asset's own simple form: M, L, Q, C with absolute whole numbers, Z. */
    private fun parse(d: String): Path {
        val p = Path(); val n = FloatArray(6); var i = 0
        while (i < d.length) {
            val cmd = d[i++]; var k = 0
            while (i < d.length && !d[i].isLetter()) {
                if (d[i] == ' ') { i++; continue }
                val neg = d[i] == '-'; if (neg) i++
                var v = 0; while (i < d.length && d[i].isDigit()) v = v * 10 + (d[i++] - '0')
                if (k < 6) n[k++] = (if (neg) -v else v).toFloat()
            }
            when (cmd) { 'M' -> p.moveTo(n[0], n[1]); 'L' -> p.lineTo(n[0], n[1]); 'Q' -> p.quadraticTo(n[0], n[1], n[2], n[3]); 'C' -> p.cubicTo(n[0], n[1], n[2], n[3], n[4], n[5]); 'Z' -> p.close() }
        }
        return p
    }
}
