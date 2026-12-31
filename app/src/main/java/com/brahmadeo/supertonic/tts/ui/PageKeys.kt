package com.brahmadeo.supertonic.tts.ui

import android.content.Context
import android.view.KeyEvent
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState

/**
 * EchoReaderTAT: the volume keys (and the page keys of a keyboard or of a reader with ink) turn the page while the book is read by
 * eye. While the voice reads they are for its loudness, as always; with a screen reader on they are its own.
 */
object PageKeys {
    val on = mutableStateOf(true); private var loaded = false
    private fun p(c: Context) = c.getSharedPreferences("Bilingual", Context.MODE_PRIVATE)
    fun load(c: Context) { if (!loaded) { loaded = true; on.value = p(c).getBoolean("volume_pages", true) } }
    fun set(c: Context, v: Boolean) { loaded = true; on.value = v; p(c).edit().putBoolean("volume_pages", v).apply() }

    /** Turns: 1 — on, −1 — back. Null — nothing to turn now. */
    @Volatile internal var turn: ((Int) -> Unit)? = null

    internal fun way(code: Int, volume: Boolean) = when (code) { KeyEvent.KEYCODE_VOLUME_DOWN -> if (volume) 1 else 0; KeyEvent.KEYCODE_VOLUME_UP -> if (volume) -1 else 0; KeyEvent.KEYCODE_PAGE_DOWN -> 1; KeyEvent.KEYCODE_PAGE_UP -> -1; else -> 0 }
    /** True — the key was for the page; the release of it is taken too, or the phone would beep and show its slider. */
    fun key(c: Context, e: KeyEvent): Boolean {
        val f = turn ?: return false; load(c); val way = way(e.keyCode, on.value); if (way == 0) return false
        if ((c.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)?.isTouchExplorationEnabled == true) return false
        if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) f(way)
        return true
    }
}

/** While [ready], the keys turn what is on this screen. */
@Composable
internal fun TurnByKeys(ready: Boolean, turn: (Int) -> Unit) {
    val now by rememberUpdatedState(turn)
    DisposableEffect(ready) { val f: (Int) -> Unit = { now(it) }; if (ready) PageKeys.turn = f; onDispose { if (PageKeys.turn === f) PageKeys.turn = null } }
}
