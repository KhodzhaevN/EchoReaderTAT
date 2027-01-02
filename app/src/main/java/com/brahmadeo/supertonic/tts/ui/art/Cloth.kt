package com.brahmadeo.supertonic.tts.ui.art

import android.content.Context
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.brahmadeo.supertonic.tts.ui.theme.BookFace
import com.brahmadeo.supertonic.tts.ui.theme.HandFace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What the letters and the figures are stamped with: metal, or a plain paint. */
internal enum class Foil(val deep: Color, val body: Color, val gleam: Color) {
    GOLD(Color(0xFFB17F2C), Color(0xFFE2B04C), Color(0xFFFFEFBE)), SILVER(Color(0xFF92A0AB), Color(0xFFC6D0D8), Color(0xFFFFFFFF)), COPPER(Color(0xFFB0623C), Color(0xFFE39A6C), Color(0xFFFFE0CA)),
    BONE(Color(0xFFC9B893), Color(0xFFEBDFC4), Color(0xFFFFFCF2)), INK(Color(0xFF15161B), Color(0xFF262830), Color(0xFF4C505C)), WINE(Color(0xFF6E1A1E), Color(0xFF8E2A2C), Color(0xFFC25A52)), PINE(Color(0xFF163C2F), Color(0xFF205643), Color(0xFF4F8F75)), FLAME(Color(0xFFB02A1E), Color(0xFFE2503A), Color(0xFFFF9C7E))
}

/** How a cover is laid out. */
internal enum class Plan { GRID, EMBLEM, FRIEZE, LATTICE, RAYS, WAVES, ORBITS }

/** The binding of one book: its cloth, its stamp, its figure, its layout. The same book has always the same one. */
internal class Binding(val cloth: Color, val foil: Foil, val motif: String, val plan: Plan) {
    val key get() = "${cloth.value}|$foil|$motif|$plan"
    companion object {
        private val OXBLOOD = Color(0xFF7E2429); private val FOREST = Color(0xFF1F4D3C); private val NAVY = Color(0xFF20385F); private val OCHRE = Color(0xFFBE882C); private val PLUM = Color(0xFF56325F); private val SLATE = Color(0xFF3E4C58)
        private val TEAL = Color(0xFF1C5E67); private val BRICK = Color(0xFFA8472C); private val OLIVE = Color(0xFF5E5D2C); private val COAL = Color(0xFF262830); private val ROSE = Color(0xFFA94E5E); private val SKY = Color(0xFF4F81A6); private val CREAM = Color(0xFFDCCFAC)
        private val BY_KIND = listOf(
            "Mystery" to listOf(COAL to Foil.GOLD, OXBLOOD to Foil.GOLD, SLATE to Foil.SILVER, NAVY to Foil.GOLD, CREAM to Foil.WINE),
            "Horror" to listOf(COAL to Foil.FLAME, PLUM to Foil.BONE, OXBLOOD to Foil.BONE, COAL to Foil.SILVER),
            "Science Fiction" to listOf(NAVY to Foil.SILVER, TEAL to Foil.GOLD, PLUM to Foil.SILVER, COAL to Foil.COPPER, BRICK to Foil.BONE),
            "Children’s" to listOf(SKY to Foil.BONE, ROSE to Foil.BONE, FOREST to Foil.GOLD, OCHRE to Foil.INK, TEAL to Foil.GOLD), "Fantasy" to listOf(PLUM to Foil.GOLD, FOREST to Foil.GOLD, SKY to Foil.BONE, TEAL to Foil.GOLD),
            "Adventure" to listOf(OCHRE to Foil.INK, TEAL to Foil.GOLD, BRICK to Foil.BONE, OLIVE to Foil.GOLD, NAVY to Foil.GOLD),
            "Comedy" to listOf(OCHRE to Foil.WINE, ROSE to Foil.BONE, CREAM to Foil.PINE, SKY to Foil.BONE), "Satire" to listOf(CREAM to Foil.INK, BRICK to Foil.BONE, OLIVE to Foil.BONE),
            "Drama" to listOf(OXBLOOD to Foil.GOLD, PLUM to Foil.GOLD, COAL to Foil.GOLD), "Poetry" to listOf(ROSE to Foil.SILVER, CREAM to Foil.PINE, TEAL to Foil.BONE),
            "Autobiography" to listOf(OLIVE to Foil.GOLD, SLATE to Foil.BONE), "Memoir" to listOf(SLATE to Foil.BONE, FOREST to Foil.BONE), "Biography" to listOf(NAVY to Foil.BONE, OLIVE to Foil.GOLD), "Travel" to listOf(SKY to Foil.BONE, OCHRE to Foil.INK),
            "Philosophy" to listOf(CREAM to Foil.INK, SLATE to Foil.SILVER, COAL to Foil.BONE), "Nonfiction" to listOf(SLATE to Foil.BONE, CREAM to Foil.WINE), "Spirituality" to listOf(CREAM to Foil.PINE, NAVY to Foil.GOLD))
        private val ANY = listOf(OXBLOOD to Foil.GOLD, FOREST to Foil.GOLD, NAVY to Foil.GOLD, ROSE to Foil.BONE, TEAL to Foil.GOLD, OLIVE to Foil.BONE, CREAM to Foil.WINE, PLUM to Foil.GOLD, BRICK to Foil.BONE, SLATE to Foil.SILVER, OCHRE to Foil.INK)
        private val GRIM = Regex("(^|[^a-z])(crime|murder|death|dead|dying|kill|blood|hell|devil|terror|prison|guilt|war|tomb|grave)"); private val DARK = listOf(COAL to Foil.GOLD, OXBLOOD to Foil.GOLD, SLATE to Foil.SILVER, COAL to Foil.COPPER)
        /** A word of the title that shows what to stamp. */
        private val WORDS = listOf("study in scarlet|sign of the four|valley of fear|holmes|sherlock|baskerville" to "sherlock-holmes", "dorian gray" to "mirror-mirror", "crime and punishment" to "scales", "karamazov" to "candle-holder", "pride and prejudice|emma|persuasion|sense and sensibility" to "quill-ink", "frankenstein" to "brain", "monte cristo" to "strongbox", "les mis" to "candle-light", "mohicans" to "feather", "walden" to "sprout", "ulysses" to "ship-bow", "metamorphosis" to "snail", "frog" to "frog", "three men in a boat" to "paper-boat", "railway children" to "steam-locomotive", "pinocchio" to "puzzle", "robin hood" to "archery-target", "don quixote" to "windmill", "anna karenina" to "steam-locomotive", "father brown" to "umbrella", "jeeves|wooster|psmith" to "bow-tie", "wizard|oz|witch|magic|enchant" to "wizard-face", "alice|wonderland|rabbit" to "pocket-watch", "looking-glass" to "chess-knight", "pooh|bee|honey" to "honeypot", "peter pan|fairy|fairies|sprite" to "fairy", "dracula|vampire|bat" to "bat", "jekyll|potion|chemist" to "test-tubes",
            "time|clock|hour|midnight" to "pocket-watch", "ghost|phantom|spirit|haunt" to "ghost", "invisible" to "invisible", "treasure|gold" to "treasure-map", "island|boat|sail" to "sailboat", "ship|sea|captain|voyage|pirate|ocean|mutiny" to "ship-wheel", "whale|moby" to "whale-tail", "lighthouse" to "lighthouse", "castle|tower" to "castle", "king|queen|prince|princess|crown|emperor|throne" to "crown", "knight|sword|arthur|war|soldier|battle" to "crossed-swords", "rose|garden|flower" to "rose", "tree|wood|forest|orchard" to "acorn",
            "moon" to "moon", "sun|summer|day|morning|dawn" to "sunrise", "night|dark|shadow" to "evil-moon", "star|planet|mars|world|worlds" to "ringed-planet", "train|railway|express|signal" to "steam-locomotive", "door|house|room|home|inn|hall|abbey" to "house-keys", "key" to "skeleton-key", "letter|letters|post" to "envelope", "heart|love|lady|wife|bride|marriage" to "crowned-heart", "ring" to "diamond-ring", "diamond|jewel|pearl|stone|moonstone" to "cut-diamond", "cat|kitten" to "cat", "dog|hound|fang|wolf|wild" to "wolf-howl", "bird|eagle|hawk|wing|wings" to "feather", "owl" to "owl", "fox" to "fox-head", "horse|beauty|rider|sage" to "chess-knight",
            "christmas|carol|chimes" to "ringing-bell", "snow|winter|north|arctic|ice" to "snowflake-1", "mystery|case|murder|clue|crime|detective|affair|adventures of" to "magnifying-glass", "thief|burglar|raffles|lupin" to "top-hat", "poison|arsenic" to "broken-bottle", "music|song|opera|violin" to "harp", "play|theatre|stage|actor" to "drama-masks", "tea|cup|supper|dinner" to "teapot", "fire|flame|lantern|lamp|light" to "lantern", "tiger|jungle|tarzan|ape" to "footsteps", "dragon|serpent|snake|worm" to "dragon-head", "devil|satan|evil|hell" to "burning-book", "gun|trail|west|ranch|virginian" to "pistol-gun", "road|journey|travels|around|walk" to "compass", "mountain|hill|heights|peak" to "mountaintop", "river|lake|water|mill" to "wave-crest", "hat|green hat" to "top-hat", "doctor|hospital" to "medicines", "school|boy|girl|little" to "kite", "money|bank|million|fortune|rich" to "strongbox", "dream|sleep" to "night-sleep", "book|library|diary|pages" to "open-book", "machine|engine|robot|electric" to "clockwork", "moth|butterfly" to "butterfly", "wine|party|gatsby|jazz" to "wine-glass", "mask|scarlet|pimpernel" to "domino-mask", "gentleman|gentlemen|earl|lord|sir|duke" to "bow-tie", "secret" to "key", "city|street|town|london|paris" to "clock-tower")
            .map { (w, m) -> Regex("(^|[^a-z])(${w})([^a-z]|$)") to m }
        private val FIGURES = mapOf("Mystery" to listOf("magnifying-glass", "key", "pocket-watch", "footsteps"), "Horror" to listOf("evil-moon", "bat", "spider-web", "candle-light"), "Science Fiction" to listOf("ringed-planet", "atom", "rocket", "clockwork"), "Children’s" to listOf("kite", "paper-boat", "duck", "balloon-dog"), "Fantasy" to listOf("fairy-wand", "crystal-ball", "unicorn", "dragon-head"),
            "Adventure" to listOf("compass", "spyglass", "mountaintop", "anchor"), "Comedy" to listOf("bow-tie", "top-hat", "umbrella", "teapot"), "Satire" to listOf("duality-mask", "juggler"), "Drama" to listOf("drama-masks"), "Poetry" to listOf("feather", "quill-ink", "harp"), "Autobiography" to listOf("quill-ink"), "Memoir" to listOf("suitcase"), "Biography" to listOf("notebook"), "Travel" to listOf("walking-boot", "compass"), "Philosophy" to listOf("owl", "scales"), "Nonfiction" to listOf("scroll-quill"), "Spirituality" to listOf("candle-flame"))
        private val COMMON = listOf("feather", "acorn", "butterfly", "rose", "key", "owl", "sprout", "mushroom", "snail", "pocket-watch", "teapot", "crown", "candle-holder", "quill-ink", "umbrella", "fox-head")

        fun of(title: String, tags: Collection<String> = emptyList()): Binding {
            val h = mix(title.hashCode()); val t = title.lowercase(); val kind = BY_KIND.firstOrNull { it.first in tags }
            // (a grim title is not bound in rose)
            val (cloth, foil) = (kind?.second ?: if (GRIM.containsMatchIn(t)) DARK else ANY).let { it[Math.floorMod(h, it.size)] }
            val word = WORDS.firstOrNull { it.first.containsMatchIn(t) }?.second
            val motif = word ?: tags.firstNotNullOfOrNull { FIGURES[it] }?.let { it[Math.floorMod(h ushr 5, it.size)] } ?: COMMON[Math.floorMod(h ushr 5, COMMON.size)]
            val plans = if (motif in SEA) listOf(Plan.WAVES, Plan.WAVES, Plan.EMBLEM) else if (motif in SPACE) listOf(Plan.ORBITS, Plan.RAYS, Plan.ORBITS) else listOf(Plan.GRID, Plan.EMBLEM, Plan.FRIEZE, Plan.LATTICE, Plan.RAYS, Plan.GRID)
            return Binding(cloth, foil, motif, plans[Math.floorMod(h ushr 11, plans.size)])
        }
        /** A story of the app: its own colour and figure; the layout by its name. */
        fun story(id: String, colour: Int, icon: String): Binding { val c = Color(colour); val h = mix(id.hashCode()); val warm = c.red > c.blue
            return Binding(c, if (warm && h % 3 == 0) Foil.BONE else if (!warm && h % 3 == 0) Foil.SILVER else Foil.GOLD, icon, listOf(Plan.RAYS, Plan.EMBLEM, Plan.RAYS, Plan.FRIEZE, Plan.EMBLEM)[Math.floorMod(h ushr 7, 5)]) }
        private val SEA = setOf("sailboat", "ship-wheel", "whale-tail", "lighthouse", "anchor", "wave-crest", "paper-boat"); private val SPACE = setOf("ringed-planet", "atom", "rocket", "moon", "sunrise", "evil-moon")
        private fun mix(x: Int): Int { var h = x * -1640531527; h = h xor (h ushr 15); h *= -2048144789; return h xor (h ushr 13) }
    }
}

/** Two pictures of a cover: the cloth with the pressed-in figures, and the stamp itself, to be filled with light. */
internal class Bound(val cloth: ImageBitmap, val stamp: ImageBitmap)

internal object Bindery {
    private val mem = object : LruCache<String, Bound>(28 * 1024 * 1024) { override fun sizeOf(key: String, value: Bound) = value.cloth.width * value.cloth.height * 8 }
    fun now(key: String): Bound? = mem.get(key)

    /** Foil seen at some angle: bands of shade and gleam along it, moved by [shift]. */
    fun foil(f: Foil, s: Size, shift: Offset): Brush { val dx = shift.x * s.width * 0.9f; val dy = shift.y * s.height * 0.5f
        return Brush.linearGradient(0f to f.deep, 0.16f to f.body, 0.30f to f.gleam, 0.40f to f.body, 0.58f to f.deep, 0.74f to f.body, 0.88f to f.gleam, 1f to f.body, start = Offset(-s.width * 0.25f + dx, -s.height * 0.1f + dy), end = Offset(s.width * 1.05f + dx, s.height * 0.95f + dy), tileMode = TileMode.Mirror) }

    fun make(c: Context, key: String, b: Binding, w: Int, h: Int, title: TextLayoutResult?, author: TextLayoutResult?, density: Float): Bound {
        val weave = Pics.soft(c, "cloth"); val figure = Glyphs.path(c, b.motif); val s = Size(w.toFloat(), h.toFloat()); val d = Density(density)
        val stamp = ImageBitmap(w, h); CanvasDrawScope().draw(d, LayoutDirection.Ltr, Canvas(stamp), s) { stamp(b, figure, title, author) }
        val cloth = ImageBitmap(w, h); CanvasDrawScope().draw(d, LayoutDirection.Ltr, Canvas(cloth), s) {
            // (the light map is a little darker than white: the colour is raised by as much)
            val tint = shade(b.cloth, 1.20f); if (weave != null) drawImage(weave, dstSize = IntSize(w, h), colorFilter = ColorFilter.tint(tint, BlendMode.Modulate)) else drawRect(b.cloth)
            val k = w / 300f; drawImage(stamp, Offset(0.9f * k, 1.0f * k), colorFilter = ColorFilter.tint(Color.White), alpha = 0.16f); drawImage(stamp, Offset(-0.8f * k, -0.9f * k), colorFilter = ColorFilter.tint(Color.Black), alpha = 0.42f)
        }
        return Bound(cloth, stamp).also { mem.put(key, it) }
    }

    /** All that is stamped, in one colour: only its shape counts. A hundredth of the width is the measure. */
    private fun DrawScope.stamp(b: Binding, figure: Path, title: TextLayoutResult?, author: TextLayoutResult?) {
        val u = size.width / 100f; val ink = Color.Black; val L = 15f * u; val R = 95f * u; val T = 5f * u; val B = size.height - 5f * u; val cx = (L + R) / 2
        fun line(r: Rect, t: Float) = drawRect(ink, r.topLeft, r.size, style = Stroke(t * u))
        fun inset(r: Rect, d: Float) = Rect(r.left + d * u, r.top + d * u, r.right - d * u, r.bottom - d * u)
        fun fig(x: Float, y: Float, s: Float, turn: Float = 0f, flip: Boolean = false) = rotate(turn, Offset(x, y)) { translate(x - s / 2, y - s / 2) { scale(s / 512f * (if (flip) -1f else 1f), s / 512f, Offset(if (flip) 0f else 0f, 0f)) { if (flip) translate(-512f, 0f) { drawPath(figure, ink) } else drawPath(figure, ink) } } }
        fun clear(r: Rect) = drawRect(ink, r.topLeft, r.size, blendMode = BlendMode.Clear)
        val frame = Rect(L, T, R, B); val th = title?.size?.height?.toFloat() ?: 0f; val ah = author?.size?.height?.toFloat() ?: 0f
        fun words(l: TextLayoutResult?, y: Float) { if (l != null) drawText(l, ink, Offset(cx - l.size.width / 2f, y)) }
        /** The plain field with the name on it. */
        fun field(y: Float, pad: Float = 4f): Rect { val w = (title!!.size.width / 2f + pad * 1.3f * u).coerceAtMost((R - L) / 2 - 4f * u); return Rect(cx - w, y - th / 2 - pad * u, cx + w, y + th / 2 + pad * u) }
        fun plate(y: Float, pad: Float = 4f): Rect { val r = field(y, pad); clear(Rect(r.left - 1.6f * u, r.top - 1.6f * u, r.right + 1.6f * u, r.bottom + 1.6f * u)); line(r, 0.8f); line(inset(r, 1.5f), 0.35f); words(title, y - th / 2); return r }
        fun low(): Rect? { if (author == null) return null; val y = B - 5f * u - ah; val w = author.size.width / 2f + 3f * u; return Rect(cx - w, y - 1.4f * u, cx + w, y + ah + 1.4f * u) }
        /** A figure stands here only if nothing written is in its way. */
        fun free(x: Float, y: Float, s: Float, vararg of: Rect?) = of.none { it != null && it.overlaps(Rect(x - s * 0.52f, y - s * 0.50f, x + s * 0.52f, y + s * 0.50f)) }
        fun foot() { if (author != null) { val y = B - 5f * u - ah; val w = author.size.width / 2f + 3f * u; clear(Rect(cx - w, y - 1.4f * u, cx + w, y + ah + 1.4f * u)); words(author, y) } }
        when (b.plan) {
            Plan.GRID -> { val f = if (title != null) field(size.height * 0.36f) else null; val end = low()?.top?.minus(1f * u) ?: (B - 2f * u); clipRect(L + 2.4f * u, T + 2.4f * u, R - 2.4f * u, B - 2.4f * u) { val s = 15f * u; val gx = 19.6f * u; val gy = 17.6f * u
                    fun row(y: Float, odd: Boolean) { var x = cx - 3 * gx + (if (odd) gx / 2 else 0f); while (x < R + s) { fig(x, y, s, if (odd) 8f else -8f, odd); drawCircle(ink, 0.8f * u, Offset(x + gx / 2, y)); x += gx } }
                    // the rows are counted from the plate, up and down: none is cut by it
                    if (f == null) { var y = T + 11f * u; var i = 0; while (y < end - s * 0.4f) { row(y, i++ % 2 == 1); y += gy } }
                    else { var y = f.top - s * 0.66f - 1.6f * u; var i = 0; while (y > T - s) { row(y, i++ % 2 == 1); y -= gy }; y = f.bottom + s * 0.66f + 1.6f * u; i = 0; while (y < end - s * 0.45f) { row(y, i++ % 2 == 1); y += gy } } }
                line(frame, 1.0f); line(inset(frame, 1.9f), 0.4f); if (title != null) plate(size.height * 0.36f); foot() }
            Plan.EMBLEM -> { line(frame, 1.0f); line(inset(frame, 2.2f), 0.4f); val i = inset(frame, 2.2f)
                for ((x, y) in listOf(i.left to i.top, i.right to i.top, i.left to i.bottom, i.right to i.bottom)) { val sx = if (x == i.left) 1f else -1f; val sy = if (y == i.top) 1f else -1f
                    for (k in 1..3) drawArc(ink, if (sx > 0) (if (sy > 0) 0f else 270f) else (if (sy > 0) 90f else 180f), 90f, false, Offset(x - k * 3.6f * u, y - k * 3.6f * u), Size(k * 7.2f * u, k * 7.2f * u), style = Stroke((if (k == 3) 0.7f else 0.35f) * u)) }
                // the figure takes what the name leaves it
                if (title == null) fig(cx, size.height * 0.47f, 52f * u) else { val top = T + (if (title.lineCount > 2) 13f else 17f) * u; words(title, top); val from = top + th + 4f * u; rule(cx, from, 15f * u, u, ink); val to = B - 11f * u - ah; val s = minOf(43f * u, to - from - 7f * u); fig(cx, (from + to) / 2, s) }
                if (author != null) { words(author, B - 9f * u - ah) } }
            Plan.FRIEZE -> { line(frame, 0.9f); val band = 21f * u
                for (y0 in listOf(T, B - band)) { drawLine(ink, Offset(L, if (y0 == T) y0 + band else y0), Offset(R, if (y0 == T) y0 + band else y0), 0.9f * u); drawLine(ink, Offset(L, if (y0 == T) y0 + band + 1.8f * u else y0 - 1.8f * u), Offset(R, if (y0 == T) y0 + band + 1.8f * u else y0 - 1.8f * u), 0.35f * u)
                    for (k in 0..3) fig(L + (k + 0.5f) * (R - L) / 4, y0 + band / 2, 14f * u, flip = k % 2 == 1) }
                if (title != null) { val y = size.height * 0.45f; words(title, y - th / 2); rule(cx, y - th / 2 - 5f * u, 18f * u, u, ink); rule(cx, y + th / 2 + 5f * u, 18f * u, u, ink) } else fig(cx, size.height / 2, 44f * u); if (author != null) words(author, B - band - 6f * u - ah) }
            Plan.LATTICE -> { val f = if (title != null) field(size.height * 0.40f, 5f) else null; clipRect(L + 1.8f * u, T + 1.8f * u, R - 1.8f * u, B - 1.8f * u) { val g = 20f * u; var k = -12; while (k < 26) { val x = L + k * g; drawLine(ink, Offset(x, T), Offset(x + (B - T) * 0.72f, B), 0.35f * u); drawLine(ink, Offset(x + g, T), Offset(x + g - (B - T) * 0.72f, B), 0.35f * u); k++ }
                    val gy = g / 0.72f; var row = 0; var y = T + gy / 2; while (y < B + g) { var x = L + (if (row % 2 == 0) g / 2 else 0f); while (x < R + g) { if (free(x, y, 9.5f * u, f, low())) fig(x, y, 9.5f * u); x += g }; y += gy / 2; row++ } }
                line(frame, 1.0f); line(inset(frame, 1.8f), 0.4f); if (title != null) plate(size.height * 0.40f, 5f); foot() }
            Plan.RAYS -> { val o = Offset(cx, size.height * (if (title == null) 0.48f else 0.60f)); clipRect(L + 2f * u, T + 2f * u, R - 2f * u, B - 2f * u) { val n = 40; for (i in 0 until n) { val a = 2 * PI * i / n; val w = if (i % 2 == 0) 0.018 else 0.006; val p = Path().apply { moveTo(o.x + (29 * u * cos(a)).toFloat(), o.y + (29 * u * sin(a)).toFloat()); lineTo(o.x + (190 * u * cos(a - w)).toFloat(), o.y + (190 * u * sin(a - w)).toFloat()); lineTo(o.x + (190 * u * cos(a + w)).toFloat(), o.y + (190 * u * sin(a + w)).toFloat()); close() }; drawPath(p, ink) } }
                line(frame, 1.0f); line(inset(frame, 1.9f), 0.4f); drawCircle(ink, 29f * u, o, blendMode = BlendMode.Clear); drawCircle(ink, 27.5f * u, o, style = Stroke(0.9f * u)); drawCircle(ink, 25.6f * u, o, style = Stroke(0.35f * u)); fig(o.x, o.y, 33f * u); if (title != null) plate(T + 11f * u + th / 2 + 4f * u); foot() }
            Plan.WAVES -> { line(frame, 1.0f); line(inset(frame, 1.9f), 0.4f); clipRect(L + 2.2f * u, size.height * 0.60f, R - 2.2f * u, B - 2.2f * u) { val r = 10f * u; var row = 0; var y = size.height * 0.60f + r
                    while (y < B + r) { var x = L - r + (if (row % 2 == 0) 0f else r); while (x < R + 2 * r) { drawCircle(ink, r, Offset(x, y), blendMode = BlendMode.Clear); for (q in listOf(0.98f, 0.70f, 0.42f)) drawCircle(ink, r * q, Offset(x, y), style = Stroke(0.55f * u)); x += 2 * r }; y += r * 0.52f; row++ } }
                fig(cx, size.height * (if (title == null) 0.34f else 0.455f), (if (title == null) 46f else 33f) * u); if (title != null) { words(title, T + 9f * u) }; foot() }
            Plan.ORBITS -> { line(frame, 1.0f); line(inset(frame, 1.9f), 0.4f); val o = Offset(cx, size.height * (if (title == null) 0.48f else 0.62f)); clipRect(L + 2.2f * u, T + 2.2f * u, R - 2.2f * u, B - 2.2f * u) {
                    for (i in 0..46) { val x = L + Fire.hash(i, 81) * (R - L); val y = T + Fire.hash(i, 82) * (B - T); drawCircle(ink, (0.25f + 0.45f * Fire.hash(i, 83)) * u, Offset(x, y)) }
                    for (i in 1..4) { val r = (20f + i * 9.5f) * u; drawCircle(ink, r, o, style = Stroke((if (i % 2 == 0) 0.7f else 0.3f) * u)); val a = Fire.hash(i, 84) * 6.28f; val p = o + Offset(r * cos(a), r * sin(a)); drawCircle(ink, 2.6f * u, p, blendMode = BlendMode.Clear); drawCircle(ink, 1.7f * u, p) } }
                drawCircle(ink, 20f * u, o, blendMode = BlendMode.Clear); fig(o.x, o.y, 34f * u); if (title != null) plate(T + 11f * u + th / 2 + 4f * u); foot() }
        }
        // the spine: three thin bands
        for (y in listOf(0.10f, 0.50f, 0.90f)) drawRect(ink, Offset(0.5f * u, size.height * y), Size(6.6f * u, 0.9f * u))
    }
    private fun DrawScope.rule(x: Float, y: Float, half: Float, u: Float, ink: Color) { drawLine(ink, Offset(x - half, y), Offset(x - 2.4f * u, y), 0.4f * u); drawLine(ink, Offset(x + 2.4f * u, y), Offset(x + half, y), 0.4f * u)
        drawPath(Path().apply { moveTo(x, y - 1.5f * u); lineTo(x + 1.5f * u, y); lineTo(x, y + 1.5f * u); lineTo(x - 1.5f * u, y); close() }, ink) }

    /** The name as it is set on the cover: as large as four lines allow. */
    fun set(tm: TextMeasurer, title: String, w: Int, plan: Plan, density: Density): TextLayoutResult { val u = w / 100f; val wide = (if (plan == Plan.GRID || plan == Plan.LATTICE || plan == Plan.RAYS || plan == Plan.ORBITS) 62f else 68f) * u; val most = (if (plan == Plan.FRIEZE) 62f else if (plan == Plan.WAVES) 42f else 46f) * u
        val cut = title.substringBefore(": ").let { if (it.length > 52) it.take(50).trimEnd() + "…" else it }; var px = (if (plan == Plan.FRIEZE) 15.5f else 13.5f) * u; var r: TextLayoutResult; val longest = cut.split(' ', '-').maxOf { it.length }
        // (a phone breaks a line after a hyphen only where a break is allowed aloud)
        val told = cut.replace("-", "-\u200B")
        do { r = tm.measure(told, TextStyle(fontFamily = BookFace, fontWeight = FontWeight.ExtraBold, fontSize = with(density) { px.toSp() }, lineHeight = with(density) { (px * 1.02f).toSp() }, textAlign = TextAlign.Center, fontFeatureSettings = "lnum"), constraints = Constraints(maxWidth = wide.toInt().coerceAtLeast(1)))
            px *= 0.9f } while (px > 4.6f * u && (r.size.height > most || r.lineCount > 4 || longest * px * 0.60f > wide))
        return r }
    fun sign(tm: TextMeasurer, author: String, w: Int, density: Density): TextLayoutResult = tm.measure(author, TextStyle(fontFamily = HandFace, fontWeight = FontWeight.Bold, fontSize = with(density) { (6.4f * w / 100f).toSp() }), constraints = Constraints(maxWidth = (70f * w / 100f).toInt().coerceAtLeast(1)), maxLines = 1)
}

/**
 * A cloth-bound book. [words] false — the figure alone (small ones, where the name stands beside). [live] — the stamp shines by
 * the tilt of the phone: for the large ones, a few on the screen.
 */
@Composable
internal fun ClothCover(title: String, author: String, modifier: Modifier = Modifier, binding: Binding? = null, tags: Collection<String> = emptyList(), words: Boolean = true, live: Boolean = false, share: Float = 0f) {
    val b = remember(title, binding?.key) { binding ?: Binding.of(title, tags) }
    BoxWithConstraints(modifier.aspectRatio(0.667f).semantics { contentDescription = title }) {
        val density = LocalDensity.current; val w = constraints.maxWidth.coerceIn(24, 720); val front = (w / THICK).toInt(); val h = (front * 1.5f).toInt(); val c = LocalContext.current; val tm = rememberTextMeasurer(0)
        val name = remember(title, front, words) { if (words) Bindery.set(tm, title, front, b.plan, density) else null }; val sign = remember(author, front, words) { if (words && author.isNotBlank()) Bindery.sign(tm, author, front, density) else null }
        val key = "$title|${b.key}|$front|$words"; val made by produceState(Bindery.now(key), key) { value = Bindery.now(key) ?: withContext(Dispatchers.Default) { Bindery.make(c, key, b, front, h, name, sign, density.density) } }
        val run = live && rememberLive(); val tilt by rememberTilt(run); val come by animateFloatAsState(if (made != null) 1f else 0f, tween(if (Bindery.now(key) != null) 0 else 180), label = "cover")
        Canvas(Modifier.fillMaxSize()) { bound(b, made, come, tilt, run, share) }
    }
}
/** The book itself, as wide as the canvas: boards, pages, and the front of [m] (none yet — plain cloth). */
internal fun DrawScope.bound(b: Binding, m: Bound?, come: Float = 1f, tilt: Offset = Offset.Zero, run: Boolean = false, share: Float = 0f) {
    val fw = size.width / THICK; val fh = fw * 1.5f; val u = fw / 100f; val r = CornerRadius(1.6f * u)
    // its shadow on what it stands on, the back board, the pages, the front
    drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.30f)), 0f, fh + 5f * u), Offset(2.5f * u, 5f * u), Size(fw + 3.4f * u, fh), CornerRadius(4f * u), alpha = 0.55f)
    drawRoundRect(shade(b.cloth, 0.52f), Offset(1.5f * u, 2.6f * u), Size(fw + 2.0f * u, fh - 0.4f * u), r)
    drawRect(Brush.horizontalGradient(listOf(Color(0xFFB9AA88), Color(0xFFEFE5CB), Color(0xFFC9BB99)), fw - u, fw + 2.6f * u), Offset(fw - 2f * u, 2.2f * u), Size(4.3f * u, fh - 2.0f * u))
    for (i in 1..3) drawLine(Color(0xFF9B8B68).copy(alpha = 0.45f), Offset(fw + (i * 0.62f) * u, 2.4f * u), Offset(fw + (i * 0.62f) * u, fh), 0.16f * u)
    drawRect(Brush.verticalGradient(listOf(Color(0xFFE6DAB9), Color(0xFFA89870)), fh - u, fh + 1.8f * u), Offset(2f * u, fh - u), Size(fw + 0.4f * u, 2.4f * u))
    if (m == null || come < 1f) drawRoundRect(b.cloth, size = Size(fw, fh), cornerRadius = r)
    if (m != null) { val to = IntSize(fw.toInt(), fh.toInt())
        drawImage(m.cloth, dstSize = to, alpha = come)
        drawIntoCanvas { cv -> cv.saveLayer(Rect(0f, 0f, fw, fh), Paint()); drawRect(Bindery.foil(b.foil, Size(fw, fh), Offset(tilt.x + 0.10f, tilt.y)), size = Size(fw, fh), alpha = come); drawImage(m.stamp, dstSize = to, blendMode = BlendMode.DstIn); cv.restore() }
        // a soft sheen that goes over the cloth with the light
        if (run) { val x = fw * (0.30f + tilt.x * 0.55f); drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.13f), Color.Transparent), Offset(x, fh * (0.20f + tilt.y * 0.25f)), fw * 0.95f), size = Size(fw, fh)) } }
    if (share > 0f) ribbon(fw, fh, u, share)
}
private const val THICK = 1.035f

/** A book that came with a picture of its own: the same binding, the picture on its front. */
@Composable
internal fun PictureCover(image: ImageBitmap, title: String, modifier: Modifier = Modifier, share: Float = 0f) = Canvas(modifier.aspectRatio(0.667f).semantics { contentDescription = title }) {
    val fw = size.width / THICK; val fh = fw * 1.5f; val u = fw / 100f; val r = CornerRadius(1.6f * u)
    drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.30f)), 0f, fh + 5f * u), Offset(2.5f * u, 5f * u), Size(fw + 3.4f * u, fh), CornerRadius(4f * u), alpha = 0.55f)
    drawRoundRect(Color(0xFF3A332C), Offset(1.5f * u, 2.6f * u), Size(fw + 2.0f * u, fh - 0.4f * u), r)
    drawRect(Brush.horizontalGradient(listOf(Color(0xFFB9AA88), Color(0xFFEFE5CB), Color(0xFFC9BB99)), fw - u, fw + 2.6f * u), Offset(fw - 2f * u, 2.2f * u), Size(4.3f * u, fh - 2.0f * u))
    for (i in 1..3) drawLine(Color(0xFF9B8B68).copy(alpha = 0.45f), Offset(fw + (i * 0.62f) * u, 2.4f * u), Offset(fw + (i * 0.62f) * u, fh), 0.16f * u)
    drawRect(Brush.verticalGradient(listOf(Color(0xFFE6DAB9), Color(0xFFA89870)), fh - u, fh + 1.8f * u), Offset(2f * u, fh - u), Size(fw + 0.4f * u, 2.4f * u))
    // the picture fills the front: what does not fit is cut evenly
    val k = maxOf(fw / image.width, fh / image.height); val sw = (fw / k).toInt().coerceIn(1, image.width); val sh = (fh / k).toInt().coerceIn(1, image.height)
    drawImage(image, srcOffset = androidx.compose.ui.unit.IntOffset((image.width - sw) / 2, (image.height - sh) / 2), srcSize = IntSize(sw, sh), dstSize = IntSize(fw.toInt(), fh.toInt()), filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)
    // the fold by the spine and the gloss of the paper
    drawRect(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.34f), 0.035f to Color.White.copy(alpha = 0.16f), 0.075f to Color.Black.copy(alpha = 0.24f), 0.115f to Color.White.copy(alpha = 0.10f), 0.17f to Color.Transparent, endX = fw), size = Size(fw, fh))
    drawRect(Brush.linearGradient(0f to Color.White.copy(alpha = 0.16f), 0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.18f), start = Offset.Zero, end = Offset(fw, fh)), size = Size(fw, fh))
    if (share > 0f) ribbon(fw, fh, u, share)
}

/** How much is read: a ribbon that hangs out of the book. */
private fun DrawScope.ribbon(fw: Float, fh: Float, u: Float, share: Float) { val rw = 8.5f * u; val x = fw - 17f * u; val len = fh * (0.16f + 0.78f * share.coerceIn(0f, 1f)); val p = Path().apply { moveTo(x, -1.5f * u); lineTo(x + rw, -1.5f * u); lineTo(x + rw, len); lineTo(x + rw / 2, len - rw * 0.55f); lineTo(x, len); close() }
    translate(0.8f * u, 1.0f * u) { drawPath(p, Color.Black.copy(alpha = 0.30f)) }; drawPath(p, Brush.horizontalGradient(listOf(Color(0xFFB5302A), Color(0xFFE0604C), Color(0xFF9C2420)), x, x + rw)) }
