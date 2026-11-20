package com.ivandev.compactpdf

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.ivandev.compactpdf.ui.theme.CompactPdfTheme
import com.google.android.play.core.splitcompat.SplitCompat
import android.util.Log


class MainActivity : AppCompatActivity() {
    private val mainModel: MainModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mainModel.loadPreferences(applicationContext)
        enableEdgeToEdge()
        processIntent(intent)

        setContent {
            CompactPdfTheme {
                MainScreen(viewModel = mainModel)
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        SplitCompat.installActivity(this)  // Para conmutar en caliente los idiomas
    }

    // Captura nuevos PDFs si la app ya estaba abierta en segundo plano
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        processIntent(intent)
    }

    // Función auxiliar para extraer el URI del archivo externo
    private fun processIntent(intent: Intent?) {
        if (intent != null && intent.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->  // Si contiene número de pagina acabará en #page=n
                val fragment = uri.fragment  // Extraer el fragmento (lo que va después del #)
                var page = 1
                if (!fragment.isNullOrEmpty() && fragment.startsWith("page=")) {
                    // Extraer solo el número después de "page="
                    val pageStr = fragment.substringAfter("page=")
                    page = pageStr.toIntOrNull() ?: 1
                }
                mainModel.currentPage = page
                mainModel.pdfUri = uri
            }
            mainModel.externallyOpenned = true
        }
    }
}
