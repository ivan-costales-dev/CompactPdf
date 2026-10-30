package com.ivandev.compactpdf

import android.content.Context
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.graphics.pdf.PdfRenderer


data class SearchResult(
    val pageIndex: Int,
    val bounds: RectF
)

class PdfTextSearcher(private val context: Context) {
    /**
     * Busca texto usando las APIs nativas del sistema operativo Android
     */
    fun search(pdfUri: Uri, query: String, onProgressUpdate: (Float) -> Unit): List<SearchResult> {
        val resultados = mutableListOf<SearchResult>()
        // Android 15 (API 35) o superior
        if (query.isBlank() || Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return resultados

        try {
            context.contentResolver.openFileDescriptor(pdfUri, "r")?.use { pfd ->
                val renderer = PdfRenderer(pfd)
                val pageCount = renderer.pageCount
                var pageHeight: Int

                for (i in 0 until pageCount) {
                    onProgressUpdate((i + 1).toFloat() / pageCount.toFloat())
                    renderer.openPage(i).use { page ->
                        pageHeight = page.height
                        val textMatches = page.searchText(query)
                        for (match in textMatches) {
                            for (bounds in match.bounds) {
                                bounds.top = pageHeight - bounds.top + 1
                                bounds.bottom = pageHeight - bounds.bottom
                                resultados.add(SearchResult(i, bounds))
                            }
                        }
                    }
                }
                renderer.close()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return resultados
    }
}
