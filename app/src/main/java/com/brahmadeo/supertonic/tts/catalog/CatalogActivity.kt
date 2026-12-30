package com.brahmadeo.supertonic.tts.catalog

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.brahmadeo.supertonic.tts.ui.theme.SupertonicTheme

/** EchoReaderTAT, «Каталог»: free books, chosen by the words the reader knows; brought into the library by one touch. Gives back the book to be opened. */
class CatalogActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(com.brahmadeo.supertonic.tts.utils.AppLanguage.wrap(newBase))

    companion object { const val RESULT_PATH = "path"; const val RESULT_TEST = "test"
        fun intent(c: Context) = Intent(c, CatalogActivity::class.java) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(); super.onCreate(savedInstanceState); com.brahmadeo.supertonic.tts.utils.NoAutofill.apply(this)
        setContent { SupertonicTheme { CatalogScreen(onBack = { finish() }, onOpen = { p -> setResult(RESULT_OK, Intent().putExtra(RESULT_PATH, p)); finish() },
            onTest = { startActivity(com.brahmadeo.supertonic.tts.read.ReadActivity.test(this)) }) } }
    }
}
