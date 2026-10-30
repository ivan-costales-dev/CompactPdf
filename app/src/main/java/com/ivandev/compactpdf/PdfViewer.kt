package com.ivandev.compactpdf

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.view.GestureDetector
import android.view.MotionEvent
import com.github.barteksc.pdfviewer.PDFView
import com.github.barteksc.pdfviewer.link.LinkHandler
import com.github.barteksc.pdfviewer.model.LinkTapEvent
import com.github.barteksc.pdfviewer.scroll.DefaultScrollHandle
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.abs
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler


class PdfViewer(context: Context, val allowDrawer: Boolean) : PDFView(context, null) {
    private var isScrolling = false
    private val linkPaint = android.graphics.Paint().apply {
        color = Color.argb(40, 0, 122, 255)
        style = android.graphics.Paint.Style.FILL
    }
    private val searchPaint = android.graphics.Paint().apply {
        color = Color.argb(100, 255, 40, 40)
        style = android.graphics.Paint.Style.FILL
    }

    private val customGestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (zoom > 1.0f) {
                resetZoomWithAnimation()
            } else {
                zoomWithAnimation(e.x, e.y, 4f)
            }
            return super.onDoubleTapEvent(e)
        }
    })

    private var x = 0f
    private var y = 0f
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_DOWN || ev.action == MotionEvent.ACTION_MOVE || ev.action == MotionEvent.AXIS_PRESSURE) {
            val activationMarginDp = 70f
            val activationMarginPx = activationMarginDp * context.resources.displayMetrics.density
            var bypassDrawer = ev.x > activationMarginPx

            if (zoom == 1f && allowDrawer) {
                val dx = ev.x - x
                val dy = ev.y - y
                if (abs(dx) > abs(dy) * 10f && dx > 5f) bypassDrawer = false
            }
            x = ev.x
            y = ev.y
            parent?.requestDisallowInterceptTouchEvent(bypassDrawer)
        }

        customGestureDetector.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    private var forceAsyncCleanup = false
    override fun onDetachedFromWindow() {
        stopFling()  // Detener cualquier animación, scroll o inercia de inmediato
        forceAsyncCleanup = true
        super.onDetachedFromWindow()
    }

    override fun recycle() {
        if (!forceAsyncCleanup) {
            super.recycle()
            return
        }
        try {
            val pdfFileField = PDFView::class.java.getDeclaredField("pdfFile").apply { isAccessible = true }
            val pdfFileInstance = pdfFileField.get(this)
            if (pdfFileInstance != null) {
                pdfFileField.set(this, null) // Remover la referencia nativa del Main Thread para que la UI no se quede congelada

                // Mandar el cierre definitivo del PDF nativo al pool de subprocesos I/O
                val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
                    Log.e("PdfViewer", "Error releasing native PDF", throwable)
                }
                CoroutineScope(Dispatchers.IO + exceptionHandler).launch {
                    try {
                        val disposeMethod = pdfFileInstance.javaClass.getDeclaredMethod("dispose")
                        disposeMethod.isAccessible = true
                        disposeMethod.invoke(pdfFileInstance)  // Esto puede tardar varios segundos si el pdf abierto era grande
                    } catch (e: Throwable) {
                        Log.e("PdfViewer", "Error releasing native PDF file")
                    }
                }
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }
        super.recycle()
    }

    fun highlightScroll() {
        removeCallbacks(stopScrollRunnable)

        if (!isScrolling) {
            isScrolling = true
            invalidate()
        }

        postDelayed(stopScrollRunnable, 50)
    }

    fun linkHighlightDraw(canvas: Canvas, viewModel: MainModel, pageWidth: Float, pageHeight: Float, displayedPage: Int) {
        if (isScrolling) return

        val links = getLinks(displayedPage) ?: emptyList()
        if (links.isEmpty()) return

        for (link in links) {
            val bounds = link.bounds ?: continue
            val rectF = viewModel.mapToCanvas(displayedPage, pageWidth, pageHeight, bounds)
            canvas.drawRect(rectF, linkPaint)
        }
    }

    fun searchHighlightDraw(canvas: Canvas, viewModel: MainModel, pageWidth: Float, pageHeight: Float, displayedPage: Int) {
        if (isScrolling) return

        val matchesInPage = viewModel.searchResults[displayedPage] ?: return
        for (match in matchesInPage) {
            val rectF = viewModel.mapToCanvas(displayedPage, pageWidth, pageHeight, match.bounds)
            canvas.drawRect(rectF, searchPaint)
        }
    }

    private val stopScrollRunnable = Runnable {
        isScrolling = false
        invalidate()
    }
}

class CustomScrollHandle : DefaultScrollHandle {
    var onStartDragging: (() -> Unit)? = null
    var onStopDragging: (() -> Unit)? = null

    constructor(context: Context) : super(context)
    constructor(context: Context, inverted: Boolean) : super(context, inverted)

    fun Int.toDp(context: Context): Int {
        val density = context.resources.displayMetrics.density
        return (this / density).toInt()
    }

    fun Int.toPx(context: Context): Int {
        val density = context.resources.displayMetrics.density
        return (this * density).toInt()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun setupLayout(pdfView: PDFView?) {
        super.setupLayout(pdfView)

        setTextColor(Color.WHITE)

        val lp = layoutParams
        lp.width = 64.toPx(context) // 60.toDp(context)
        lp.height = 42.toPx(context) //20.toDp(context)
        setLayoutParams(lp)

        this.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> onStartDragging?.invoke()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> onStopDragging?.invoke()
            }
            super.onTouchEvent(event)
        }
    }
}

/**
 * Gestiona de forma estricta los eventos de links internos detectados en el Canvas
 */
class CustomLinkHandler(
    private val pdfView: PdfViewer,
    private val enableLinks: () -> Boolean,
    private val enableUrlLinks: () -> Boolean,
    private val onLinkTapped: (origPage: Int) -> Unit
) : LinkHandler {

    override fun handleLinkEvent(event: LinkTapEvent?) {
        try {
            if (!enableLinks() || event == null) return
            val link = event.link ?: return

            if (!link.uri.isNullOrBlank()) {
                if (!enableUrlLinks()) return
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link.uri))
                    // Asegura que se abra fuera de la tarea de nuestra app si es necesario
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    pdfView.context.startActivity(intent)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                return
            }

            val origPage = pdfView.currentPage
            val destPage = link.destPageIdx
            if (destPage >= 0) {
                if (pdfView.zoom != 1.0f) pdfView.resetZoomWithAnimation()
                pdfView.jumpTo(destPage)
                onLinkTapped(origPage)
            }
        } catch (e: Throwable) {
        }
    }
}
