package com.ivandev.compactpdf

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.ui.platform.LocalContext
import com.ivandev.compactpdf.ui.theme.CompactPdfTheme


class MainActivity : ComponentActivity() {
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
