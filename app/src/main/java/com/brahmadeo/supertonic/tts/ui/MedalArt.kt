package com.brahmadeo.supertonic.tts.ui

import com.brahmadeo.supertonic.tts.utils.MedalShape
import com.brahmadeo.supertonic.tts.utils.Tier

/**
 * EchoReaderTAT: what a medal is — its shape, the enamel's colour (the series', or the book cover's), its rarity, its figure.
 * It is drawn in [com.brahmadeo.supertonic.tts.ui.art.Medals]. The figures: game-icons.net (CC BY 3.0, see THIRD_PARTY.md).
 */
object MedalArt {
    class Look(val shape: MedalShape, val color: Int, val tier: Tier, val icon: String, val locked: Boolean = false) {
        val key get() = "$shape|$color|$tier|$icon|$locked"
    }

    private val icons = HashMap<String, String>()

    /** The figures' outlines («name TAB path» by lines), read once. */
    @Synchronized fun load(lines: Sequence<String>) {
        if (icons.isEmpty()) for (l in lines) { val t = l.indexOf('\t'); if (t > 0) icons[l.substring(0, t)] = l.substring(t + 1) }
    }
    val loaded get() = icons.isNotEmpty()
    /** The outline as it is written, for those who draw it themselves. */
    @Synchronized internal fun outlineOf(name: String): String? = icons[name]

    /** The colour that stands for a rarity in the interface. */
    fun tierColor(t: Tier): Int = when (t) {
        Tier.COMMON -> 0xFFB4713C; Tier.RARE -> 0xFF7F8C98; Tier.EPIC -> 0xFFC8921C; Tier.LEGEND -> 0xFFD0563F; Tier.PLATINUM -> 0xFF6D7FC0
    }.toInt()
}
