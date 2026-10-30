package com.ivandev.compactpdf

import android.content.Context
import androidx.compose.ui.res.stringResource
import com.shockwave.pdfium.PdfDocument
import com.shockwave.pdfium.PdfiumCore
import java.lang.reflect.Method

data class IndexItem(
    val title: String,
    val pageIndex: Int,
    val level: Int,
    val path: String,
    val hasChilds: Boolean,
    var isExpanded: Boolean,
    val nativePointer: Long // Guardamos el puntero para poder buscar sus hijos después
)

class PdfOutlineExtractor(val context: Context, private val pdfiumCore: PdfiumCore) {

    private val methodGetFirstChildBookmark: Method? = try {
        PdfiumCore::class.java.getDeclaredMethod("nativeGetFirstChildBookmark", java.lang.Long.TYPE, Long::class.javaObjectType).apply { isAccessible = true }
    } catch (e: Throwable) { null }

    private val methodGetSiblingBookmark: Method? = try {
        PdfiumCore::class.java.getDeclaredMethod("nativeGetSiblingBookmark", java.lang.Long.TYPE, java.lang.Long.TYPE).apply { isAccessible = true }
    } catch (e: Throwable) { null }

    private val methodGetBookmarkTitle: Method? = try {
        PdfiumCore::class.java.getDeclaredMethod("nativeGetBookmarkTitle", java.lang.Long.TYPE).apply { isAccessible = true }
    } catch (e: Throwable) { null }

    private val methodGetBookmarkDestIndex: Method? = try {
        PdfiumCore::class.java.getDeclaredMethod("nativeGetBookmarkDestIndex", java.lang.Long.TYPE, java.lang.Long.TYPE).apply { isAccessible = true }
    } catch (e: Throwable) { null }

    /**
     * Extrae ÚNICAMENTE los marcadores principales del PDF (Nivel 0)
     */
    fun extraerMarcadoresRaiz(pdfDocument: PdfDocument): List<IndexItem> {
        val mNativeDocPtr = try {
            PdfDocument::class.java.getDeclaredField("mNativeDocPtr").apply { isAccessible = true }.get(pdfDocument) as? Long ?: 0L
        } catch (e: Throwable) { 0L }

        if (mNativeDocPtr == 0L || methodGetFirstChildBookmark == null) return emptyList()

        val primerRaiz = try {
            methodGetFirstChildBookmark.invoke(pdfiumCore, mNativeDocPtr, null) as? Long ?: 0L
        } catch (e: Throwable) { 0L }

        return obtenerHermanos(primerRaiz, mNativeDocPtr, nivel = 0, pathPadre = "")
    }

    /**
     * Extrae los hijos directos de un marcador específico utilizando su puntero de memoria
     */
    fun extraerHijosDe(pointerPadre: Long, pdfDocument: PdfDocument, nivelPadre: Int, pathPadre: String): List<IndexItem> {
        val mNativeDocPtr = try {
            PdfDocument::class.java.getDeclaredField("mNativeDocPtr").apply { isAccessible = true }.get(pdfDocument) as? Long ?: 0L
        } catch (e: Throwable) { 0L }

        if (mNativeDocPtr == 0L || methodGetFirstChildBookmark == null || pointerPadre == 0L) return emptyList()

        val primerHijo = try {
            methodGetFirstChildBookmark.invoke(pdfiumCore, mNativeDocPtr, java.lang.Long.valueOf(pointerPadre)) as? Long ?: 0L
        } catch (e: Throwable) { 0L }

        return obtenerHermanos(primerHijo, mNativeDocPtr, nivel = nivelPadre + 1, pathPadre = pathPadre)
    }

    private fun obtenerHermanos(primerPointer: Long, docPtr: Long, nivel: Int, pathPadre: String): List<IndexItem> {
        val lista = mutableListOf<IndexItem>()
        var current = primerPointer
        var index = 0

        while (current != 0L) {
            val pathActual = if (pathPadre.isEmpty()) "$index" else "$pathPadre.$index"

            val txt = context.getString(R.string.index_title_error)
            val titulo = try { methodGetBookmarkTitle?.invoke(pdfiumCore, current) as? String ?: txt } catch (e: Throwable) { txt }
            val pagina = try { (methodGetBookmarkDestIndex?.invoke(pdfiumCore, docPtr, current) as? Long ?: 0L).toInt() } catch (e: Throwable) { 0 }

            // Verificamos si este hermano tiene hijos comprobando su estructura nativa preliminar
            val tieneHijos = try {
                (methodGetFirstChildBookmark?.invoke(pdfiumCore, docPtr, java.lang.Long.valueOf(current)) as? Long ?: 0L) != 0L
            } catch (e: Throwable) { false }

            lista.add(IndexItem(titulo, pagina, nivel, pathActual, tieneHijos, false,current))

            current = try { methodGetSiblingBookmark?.invoke(pdfiumCore, docPtr, current) as? Long ?: 0L } catch (e: Throwable) { 0L }
            index++
        }
        return lista
    }
}
