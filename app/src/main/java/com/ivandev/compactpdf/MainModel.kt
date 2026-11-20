package com.ivandev.compactpdf

import android.content.Context
import android.graphics.RectF
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shockwave.pdfium.PdfDocument
import com.shockwave.pdfium.PdfiumCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import android.graphics.PointF
import android.content.SharedPreferences
import android.os.Build
import java.util.Locale
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import android.app.Activity
import com.google.android.play.core.splitinstall.SplitInstallManagerFactory
import com.google.android.play.core.splitinstall.SplitInstallRequest
import com.google.android.play.core.splitinstall.SplitInstallStateUpdatedListener
import com.google.android.play.core.splitinstall.model.SplitInstallSessionStatus
import android.app.LocaleManager
import android.os.LocaleList

enum class DrawerMode {
    Index, Search
}

class MainModel : ViewModel() {
    private var prefs: SharedPreferences? = null

    // Referencias nativas encapsuladas
    private var nativeCore: PdfiumCore? = null
    private var nativeDoc: PdfDocument? = null
    private var searchJob: Job? = null
    private val pageScales = mutableListOf<PointF>()

    // Estado de la navegación del PDF
    var pdfUri by mutableStateOf<Uri?>(null)
    var pdfRaw: Int? by mutableStateOf(null)
    val linksBkRecord = mutableStateListOf<Int>()
    val linksFwRecord = mutableStateListOf<Int>()
    var externallyOpenned by mutableStateOf(false)

    // Estado de UI de controles
    var currentPage by mutableIntStateOf(1)
    var totalPages by mutableIntStateOf(1)
    var showJumpDialog by mutableStateOf(false)
    var textJumpDialog by mutableStateOf("")
    var infoAlertDlg by mutableStateOf("")
    var pageJumpRequest by mutableIntStateOf(-1)
    var isDraggingScrollHandle  by mutableStateOf(false)
    var showPasswordDialog by mutableStateOf(false)
    var showLanguageDialog by mutableStateOf(false)
    var pdfPassword by mutableStateOf("")
    var isPasswordIncorrect by mutableStateOf(false)
    var isConfigScreen by mutableStateOf(false)
    val isAboutScreen: Boolean
        get() { return pdfRaw == R.raw.compactpdf_licenses }
    val isPrivacyScreen: Boolean
        get() { return pdfRaw == R.raw.compactpdf_privacy_policy }
    val isHelpScreen: Boolean
        get() { return pdfRaw == R.raw.compactpdf_help }
    val isInternalPdf: Boolean
        get() { return pdfRaw != null }
    val isAndroid15orHigher: Boolean
        get() { return Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM }

    // Estado de visualización
    var showContextMenu by mutableStateOf(false)
    var menuOffset by mutableStateOf(Offset.Zero)
    var factoryKey by mutableStateOf(0)

    // Estado del Panel Lateral
    var isPanelPinned by mutableStateOf(false)
    var drawerMode by mutableStateOf(DrawerMode.Index)

    // Estado de Datos (Indice y Búsqueda)
    val indexContent = mutableStateListOf<IndexItem>()
    var searchQuery by mutableStateOf("")
    var searchResults by mutableStateOf<Map<Int, List<SearchResult>>>(emptyMap())
        private set
    var isSearching by mutableStateOf(false)
    var searchEnd by mutableStateOf(false)
    var searchProgress by mutableFloatStateOf(0f)
    var isDownloadingLanguage by mutableStateOf(false)

    // Estados persistentes
    private var _showLinks by mutableStateOf(true)
    var showLinks: Boolean
        get() = _showLinks && !isInternalPdf
        set(value) {
            _showLinks = value
            prefs?.edit()?.putBoolean("show_links", value)?.apply()
        }
    private var _darkMode by mutableStateOf(false)
    var darkMode: Boolean
        get() = _darkMode
        set(value) {
            _darkMode = value
            prefs?.edit()?.putBoolean("dark_mode", value)?.apply()
        }
    private var _isFullscreen by mutableStateOf(false)
    var isFullscreen: Boolean
        get() = _isFullscreen && !isInternalPdf
        set(value) {
            _isFullscreen = value
            prefs?.edit()?.putBoolean("is_full_screen", value)?.apply()
        }
    private var _exitOnGoBack by mutableStateOf(false)
    var exitOnGoBack: Boolean
        get() = _exitOnGoBack
        set(value) {
            _exitOnGoBack = value
            prefs?.edit()?.putBoolean("exit_on_go_back", value)?.apply()
        }
    private var _drawerStandardUnfold by mutableStateOf(false)
    var drawerStandardUnfold: Boolean
        get() = _drawerStandardUnfold
        set(value) {
            _drawerStandardUnfold = value
            prefs?.edit()?.putBoolean("drawer_standard_unfold", value)?.apply()
        }
    private var _alwaysAllowLinks by mutableStateOf(true)
    var alwaysAllowLinks: Boolean
        get() = _alwaysAllowLinks
        set(value) {
            _alwaysAllowLinks = value
            prefs?.edit()?.putBoolean("always_allow_links", value)?.apply()
        }
    private var _alwaysHideLinks by mutableStateOf(true)
    var alwaysHideLinks: Boolean
        get() = _alwaysHideLinks
        set(value) {
            _alwaysHideLinks = value
            prefs?.edit()?.putBoolean("always_hide_links", value)?.apply()
        }
    private var _disableUrlLinks by mutableStateOf(false)
    var disableUrlLinks: Boolean
        get() = _disableUrlLinks
        set(value) {
            _disableUrlLinks = value
            prefs?.edit()?.putBoolean("disable_url_links", value)?.apply()
        }
    private var _showIconLinks by mutableStateOf(true)
    var showIconLinks: Boolean
        get() = _showIconLinks
        set(value) {
            _showIconLinks = value
            prefs?.edit()?.putBoolean("show_icon_links", value)?.apply()
        }
    private var _showIconUndo by mutableStateOf(true)
    var showIconUndo: Boolean
        get() = _showIconUndo
        set(value) {
            _showIconUndo = value
            prefs?.edit()?.putBoolean("show_icon_undo", value)?.apply()
        }
    private var _showIconRedo by mutableStateOf(true)
    var showIconRedo: Boolean
        get() = _showIconRedo
        set(value) {
            _showIconRedo = value
            prefs?.edit()?.putBoolean("show_icon_redo", value)?.apply()
        }
    private var _showIconDarkMode by mutableStateOf(true)
    var showIconDarkMode: Boolean
        get() = _showIconDarkMode
        set(value) {
            _showIconDarkMode = value
            prefs?.edit()?.putBoolean("show_icon_dark_mode", value)?.apply()
        }
    private var _showIconFullscreen by mutableStateOf(true)
    var showIconFullscreen: Boolean
        get() = _showIconFullscreen
        set(value) {
            _showIconFullscreen = value
            prefs?.edit()?.putBoolean("show_icon_fullscreen", value)?.apply()
        }
    private var _appLanguage by mutableStateOf("")
    var appLanguage: String
        get() = _appLanguage
        set(value) {
            _appLanguage = value
            prefs?.edit()?.putString("app_language", value)?.apply()
        }


    fun loadPreferences(context: Context) {
        if (prefs == null) {
            prefs = context.getSharedPreferences("compact_pdf_prefs", Context.MODE_PRIVATE)

            _showLinks = prefs?.getBoolean("show_links", false) ?: false
            _darkMode = prefs?.getBoolean("dark_mode", false) ?: false
            _isFullscreen = prefs?.getBoolean("is_full_screen", false) ?: false
            _exitOnGoBack = prefs?.getBoolean("exit_on_go_back", false) ?: false
            _drawerStandardUnfold = prefs?.getBoolean("drawer_standard_unfold", true) ?: true
            _alwaysAllowLinks = prefs?.getBoolean("always_allow_links", true) ?: true
            _alwaysHideLinks = prefs?.getBoolean("always_hide_links", false) ?: false
            _disableUrlLinks = prefs?.getBoolean("disable_url_links", false) ?: false
            _showLinks = prefs?.getBoolean("show_links", true) ?: true
            _showIconLinks = prefs?.getBoolean("show_icon_links", true) ?: true
            _showIconUndo = prefs?.getBoolean("show_icon_undo", true) ?: true
            _showIconRedo = prefs?.getBoolean("show_icon_redo", true) ?: true
            _showIconDarkMode = prefs?.getBoolean("show_icon_dark_mode", true) ?: true
            _showIconFullscreen = prefs?.getBoolean("show_icon_fullscreen", true) ?: true
            _appLanguage = prefs?.getString("app_language", "") ?: ""

            changeLanguage(context, _appLanguage)
        }
    }

    fun showHelpPdf() {
        val needReset = pdfRaw != null
        isConfigScreen = false
        closeAll()
        pdfRaw = R.raw.compactpdf_help
        if (needReset) factoryKey++
    }

    fun showAboutPdf() {
        val needReset = pdfRaw != null
        isConfigScreen = false
        closeAll()
        pdfRaw = R.raw.compactpdf_licenses
        if (needReset) factoryKey++
    }

    fun showPrivacyPdf() {
        val needReset = pdfRaw != null
        isConfigScreen = false
        closeAll()
        pdfRaw = R.raw.compactpdf_privacy_policy
        if (needReset) factoryKey++
    }

    fun setScales(context: Context) {
        val core = nativeCore ?: return
        val doc = nativeDoc ?: return

        val pageCount = core.getPageCount(doc)
        val density = context.resources.displayMetrics.density
        // En el pdf las unidades están en puntos tipográgicos pt. Si UserUnit=1.0 -> 1"=72pt
        // Pdf: 1" -> 72pt   Android: 1" -> 160dp,  1dp -> density px

        pageScales.clear()
        for (page in 0 until pageCount) {
            val sizeNativo = core.getPageSize(doc, page) ?: return
            val scaleX = (density * 160f / 72f) / sizeNativo.width.toFloat()  // still need to multiply by the pageWidth
            val scaleY = (density * 160f / 72f) / sizeNativo.height.toFloat() // still need to multiply by the pageHeight
            pageScales.add(PointF(scaleX, scaleY))
        }
    }

    fun mapToCanvas(pageIndex: Int, pageWidth: Float, pageHeight: Float, rect: RectF): RectF {
        val scale = pageScales.getOrElse(pageIndex) { PointF(1f, 1f) }
        val scaleX = scale.x * pageWidth
        val scaleY = scale.y * pageHeight
        return RectF(
            rect.left * scaleX,
            pageHeight - rect.top * scaleY,
            rect.right * scaleX,
            pageHeight - rect.bottom * scaleY
        )
    }

    /**
    * Vincula el PDFView nativo y extrae sus componentes de bajo nivel
    */
    fun initFromView(pdfViewer: PdfViewer?): Boolean {
        try {
            val pdfFileField = pdfViewer?.javaClass?.superclass?.getDeclaredField("pdfFile")?.apply {
                isAccessible = true
            }
            val pdfFileInstance = pdfFileField?.get(pdfViewer) ?: return false

            nativeCore = pdfFileInstance.javaClass.getDeclaredField("pdfiumCore").apply { isAccessible = true }.get(pdfFileInstance) as? PdfiumCore
            nativeDoc = pdfFileInstance.javaClass.getDeclaredField("pdfDocument").apply { isAccessible = true }.get(pdfFileInstance) as? PdfDocument

            if (pageScales.isEmpty()) setScales(pdfViewer.context)
            if (indexContent.isEmpty()) createIndex(pdfViewer.context) else restoreIndex(pdfViewer.context)
            return true
        } catch (e: Throwable) {
            indexContent.clear()
            return false
        }
    }

    fun closeAll() {
        pdfUri = null
        pdfRaw = null
        nativeCore = null
        nativeDoc = null
        pageScales.clear()
        indexContent.clear()
        searchResults = emptyMap()
        linksBkRecord.clear()
        linksFwRecord.clear()
        currentPage = 1
        clearPassword()
    }

    override fun onCleared() {
        closeAll()
    }

    /**
     * Reconstruye recursivamente la tabla de contenidos manteniendo expandidos
     * los paths guardados en 'pathsExpandidos'
     */
    private fun restoreIndex(context: Context) {
        val core = nativeCore ?: return
        val doc = nativeDoc ?: return
        val extractor = PdfOutlineExtractor(context,core)

        val raices = extractor.extractRootBookmarks(doc)
        val listaReconstruida = mutableListOf<IndexItem>()

        // Función local recursiva para procesar cada nodo
        fun procesarNodo(marcador: IndexItem) {
            listaReconstruida.add(marcador)
            // Si el usuario ya lo tenía expandido, extraemos y procesamos sus hijos inmediatamente
            if (marcador.hasChilds && marcador.isExpanded) {
                val hijos = extractor.extractChilds(
                    pointerPadre = marcador.nativePointer,
                    pdfDocument = doc,
                    nivelPadre = marcador.level,
                    pathPadre = marcador.path
                )
                for (hijo in hijos) {
                    procesarNodo(hijo) // Llamada recursiva por si hay subniveles expandidos
                }
            }
        }

        for (raiz in raices) {
            procesarNodo(raiz)
        }

        indexContent.clear()
        indexContent.addAll(listaReconstruida)
    }

    private fun createIndex(context: Context) {
        val core = nativeCore ?: return
        val doc = nativeDoc ?: return
        val extractor = PdfOutlineExtractor(context,core)
        val raices = extractor.extractRootBookmarks(doc)
        indexContent.clear()
        indexContent.addAll(raices)
    }

    fun switchNode(context: Context, marcador: IndexItem) {
        val core = nativeCore
        val doc = nativeDoc ?: return
        if (marcador.hasChilds && core != null) {
            val estaExpandido = marcador.isExpanded
            val extractor = PdfOutlineExtractor(context,core)

            val listaTemporal = indexContent.toMutableList()  // Copia local mutable
            marcador.isExpanded = !marcador.isExpanded

            if (estaExpandido) {
                listaTemporal.removeAll { it.path.startsWith("${marcador.path}.") }
            } else {
                val hijosExtraidos = extractor.extractChilds(
                    pointerPadre = marcador.nativePointer,
                    pdfDocument = doc,
                    nivelPadre = marcador.level,
                    pathPadre = marcador.path
                )

                val indexPadre = listaTemporal.indexOfFirst { it.path == marcador.path }
                if (indexPadre != -1) {
                    listaTemporal.addAll(indexPadre + 1, hijosExtraidos)
                }
            }

            indexContent.clear()
            indexContent.addAll(listaTemporal)
        }
    }

    /**
     * Ejecuta la búsqueda usando el viewModelScope integrado para evitar memory leaks
     */
    fun performSearch(context: Context, uri: Uri, query: String) {
        searchJob?.cancel()

        searchResults = emptyMap()
        isSearching = true
        searchProgress = 0f

        val searcher = PdfTextSearcher(context.applicationContext)

        // Usamos viewModelScope: si el ViewModel se destruye, la corrutina de búsqueda se cancela automáticamente
        searchJob = viewModelScope.launch(Dispatchers.IO) {
            val resultadosObtenidos = searcher.search(uri, query) { progresoReal ->
                if (coroutineContext[Job]?.isActive == true) viewModelScope.launch(Dispatchers.Main) {
                    searchProgress = progresoReal
                }
            }

            if (coroutineContext[Job]?.isActive == true) {
                val map = resultadosObtenidos.groupBy { it.pageIndex }
                withContext(Dispatchers.Main) {
                    searchResults = map
                    isSearching = false
                    searchEnd = true
                }
            }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        searchJob = null

        searchResults = emptyMap()
        isSearching = false
        searchEnd = false
        searchProgress = 0f
    }

    fun clearPassword() {
        pdfPassword = ""
        showPasswordDialog = false
        isPasswordIncorrect = false
    }

    fun resetLinksRecord() {
        linksBkRecord.clear()
        linksFwRecord.clear()
    }

    fun showJumpDialog() {
        textJumpDialog = ""
        infoAlertDlg = ""
        showJumpDialog = true
    }

    fun jumpToDlgPage(context: Context) {
        val paginaDestino = textJumpDialog.toIntOrNull()
        if (paginaDestino != null && paginaDestino in 1..totalPages) {
            jumpToPage(paginaDestino - 1)
            showJumpDialog = false
            infoAlertDlg = ""
        } else {
            infoAlertDlg = context.getString(R.string.dlg_page_error)
        }
    }

    fun pageJumpReset() {
        pageJumpRequest = -1
    }

    fun jumpToPage(destPage: Int) {
        addLink()
        pageJumpRequest = destPage
    }

    fun jumpToPrevLink() {
        val actual = currentPage - 1
        linksBkRecord.removeLastOrNull()?.let { anterior ->
            linksFwRecord.add(actual)
            pageJumpRequest = anterior
        }
    }

    fun jumpToNextLink() {
        val actual = currentPage - 1
        linksFwRecord.removeLastOrNull()?.let { siguiente ->
            linksBkRecord.add(actual)
            pageJumpRequest = siguiente
        }
    }

    fun addLink() {
        addLink(currentPage - 1)
    }

    fun addLink(origPage: Int) {
        linksBkRecord.add(origPage)
        linksFwRecord.clear()
    }

    fun switchShowLinks() {
        showLinks = !showLinks
        if (!showLinks) resetLinksRecord()
    }

    fun switchDarkMode() {
        darkMode = ! darkMode
    }

    fun switchFullScreen() {
        isFullscreen = ! isFullscreen
    }

    fun changeLanguage(context: Context, lang: String, onComplete: () -> Unit = {}) {
        val newLocales = if (lang.isEmpty()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(lang)
        }

        if (AppCompatDelegate.getApplicationLocales() == newLocales) {
            onComplete()
            return
        }

        val splitInstallManager = SplitInstallManagerFactory.create(context)

        // Si es el idioma por defecto o ya estaba instalado, cambia al instante
        if (lang.isEmpty() || lang == "en" || splitInstallManager.installedLanguages.contains(lang)) {
            AppCompatDelegate.setApplicationLocales(newLocales)
            appLanguage = lang
            onComplete()
            return
        }

        // Iniciamos estado de descarga
        isDownloadingLanguage = true  // Iniciar estado de descarga

        val listener = object : SplitInstallStateUpdatedListener {
            override fun onStateUpdate(state: com.google.android.play.core.splitinstall.SplitInstallSessionState) {
                when (state.status()) {
                    SplitInstallSessionStatus.INSTALLED -> {
                        splitInstallManager.unregisterListener(this)
                        isDownloadingLanguage = false
                        AppCompatDelegate.setApplicationLocales(newLocales)
                        appLanguage = lang
                        onComplete()
                        (context as? Activity)?.recreate()
                    }
                    SplitInstallSessionStatus.FAILED,
                    SplitInstallSessionStatus.CANCELED -> {
                        splitInstallManager.unregisterListener(this)
                        isDownloadingLanguage = false
                        onComplete()
                    }
                    else -> { /* Descargando o instalando... */ }
                }
            }
        }

        splitInstallManager.registerListener(listener)
        val request = SplitInstallRequest.newBuilder()
            .addLanguage(Locale.forLanguageTag(lang))
            .build()
        splitInstallManager.startInstall(request)
            .addOnFailureListener {
                splitInstallManager.unregisterListener(listener)
                isDownloadingLanguage = false
                onComplete()
            }
    }
}
