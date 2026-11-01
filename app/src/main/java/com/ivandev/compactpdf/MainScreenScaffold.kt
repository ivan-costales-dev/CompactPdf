package com.ivandev.compactpdf

import androidx.compose.ui.graphics.Color
import androidx.compose.animation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.res.stringResource


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreenScaffold(
    viewModel: MainModel,
    availableWidth: Dp,
    drawerState: DrawerState,
    scope: CoroutineScope
) {
    var backColor by remember { mutableStateOf(Color.Transparent ) }
    val activity = LocalActivity.current

    Scaffold(
        modifier = Modifier.windowInsetsPadding(WindowInsets.systemBars),
        containerColor = backColor,
        topBar = {
            AnimatedVisibility(
                visible = !viewModel.isFullscreen,
                enter = EnterTransition.None,
                exit = ExitTransition.None
            ) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                viewModel.closeAll()
                                if (viewModel.exitOnGoBack && viewModel.externallyOpenned) activity?.finishAffinity()
                            },
                            modifier = Modifier.alpha(if (viewModel.isPanelPinned || viewModel.isAboutScreen || viewModel.isPrivacyScreen || viewModel.isHelpScreen) 0f else 1f)
                        )
                        { Icon(Icons.Filled.ArrowBackIosNew, stringResource(id = R.string.viewer_top_bar_icon)) } },
                    title = {
                        Row(
                            modifier = Modifier
                                .clickable { viewModel.showJumpDialog() }
                                .alpha(if (viewModel.isPanelPinned || viewModel.isAboutScreen || viewModel.isPrivacyScreen || viewModel.isHelpScreen) 0f else 1f)
                                .padding(vertical = 4.dp, horizontal = 1.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (availableWidth >= 500.dp) "${viewModel.currentPage} / ${viewModel.totalPages}" else "${viewModel.currentPage}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    },
                    actions = {
                        if (viewModel.showIconLinks) TopIconButton(  // Icono enlaces
                            onClick = { viewModel.switchShowLinks() },
                            imageVector = Icons.Default.Link,
                            contentDescription = stringResource(id = R.string.viewer_top_bar_links),
                            isActive = viewModel.showLinks
                        )

                        if (viewModel.showIconUndo) TopIconButton(  // Icono retroceder en el historial de enlaces
                            onClick = { viewModel.jumpToPrevLink() },
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = stringResource(id = R.string.viewer_top_bar_backward),
                            isActive = viewModel.linksBkRecord.isNotEmpty()
                        )

                        if (viewModel.showIconRedo) TopIconButton(  // Icono avanzar en historial de enlaces
                            onClick = { viewModel.jumpToNextLink() },
                            imageVector = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = stringResource(id = R.string.viewer_top_bar_forward),
                            isActive = viewModel.linksFwRecord.isNotEmpty()
                        )

                        if (viewModel.showIconDarkMode) TopIconButton(  // Icono modo oscuro
                            onClick = { viewModel.switchDarkMode() },
                            imageVector = Icons.Default.ModeNight,
                            contentDescription = stringResource(id = R.string.viewer_top_bar_dark_mode),
                            isActive = viewModel.darkMode
                        )

                        if (viewModel.showIconFullscreen) TopIconButton(  // Icono pantalla completa
                            onClick = { viewModel.switchFullScreen() },
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = stringResource(id = R.string.viewer_top_bar_fullscreen),
                            isActive = viewModel.isFullscreen
                        )

                        TopIconButton(  // Icono panel lateral
                            onClick = {
                                if (viewModel.isPanelPinned) {
                                    viewModel.isPanelPinned = false
                                    scope.launch {
                                        drawerState.close()
                                    }
                                } else {
                                    scope.launch {
                                        if (drawerState.isOpen) drawerState.close() else drawerState.open()
                                    }
                                }
                            },
                            imageVector = Icons.Default.Menu,
                            contentDescription = stringResource(id = R.string.viewer_top_bar_panel),
                            isActive = drawerState.targetValue == DrawerValue.Open || viewModel.isPanelPinned
                        )
                    }
                )
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier
            .fillMaxSize()
            .padding(if (viewModel.isFullscreen) PaddingValues(0.dp) else paddingValues)
        ) {
            key(viewModel.factoryKey) {  // Al cambiar factoryKey fuerza a recrear el AndroidView
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PdfViewer(ctx, viewModel.drawerStandardUnfold).apply pdfViewer@{
                            setBackgroundColor(Color.Transparent.value.toInt())
                            maxZoom = 10f

                            val scrollHandle = CustomScrollHandle(ctx).apply {
                                onStartDragging = { viewModel.isDraggingScrollHandle = true }
                                onStopDragging = { viewModel.isDraggingScrollHandle = false }
                            }

                            val configurator = when {
                                viewModel.pdfRaw != null -> {
                                    val inputStream = ctx.resources.openRawResource(viewModel.pdfRaw!!)
                                    fromStream(inputStream)
                                }
                                viewModel.pdfUri != null -> fromUri(viewModel.pdfUri)
                                else -> null
                            }

                            configurator?.apply {
                                password(viewModel.pdfPassword)
                                nightMode(viewModel.darkMode)
                                fitEachPage(true)
                                spacing(8)
                                enableAntialiasing(true)
                                enableDoubletap(false)
                                defaultPage(viewModel.currentPage - 1)
                                scrollHandle(scrollHandle)
                                linkHandler(
                                    CustomLinkHandler(
                                        this@pdfViewer,
                                        enableLinks = { viewModel.showLinks || viewModel.alwaysAllowLinks },
                                        enableUrlLinks = { !viewModel.disableUrlLinks }) { origPage ->
                                        viewModel.addLink(origPage)
                                    })
                                onPageChange { page, numberOfPages ->
                                    viewModel.currentPage = page + 1
                                }
                                onPageScroll { page, positionOffset ->
                                    highlightScroll()
                                }
                                onDrawAll { canvas, pageWidth, pageHeight, displayedPage ->
                                    if (!viewModel.isDraggingScrollHandle) {
                                        if (viewModel.showLinks && !viewModel.alwaysHideLinks) linkHighlightDraw(
                                            canvas, viewModel, pageWidth, pageHeight, displayedPage)
                                        if (viewModel.searchResults.isNotEmpty()) searchHighlightDraw(
                                            canvas, viewModel, pageWidth, pageHeight, displayedPage)
                                    }
                                }
                                onLongPress { event ->
                                    viewModel.menuOffset = Offset(event.x, event.y)
                                    if (!viewModel.isAboutScreen && !viewModel.isPrivacyScreen && !viewModel.isHelpScreen) viewModel.showContextMenu = true
                                }
                                onError { throwable ->
                                    val errorMsg = throwable.message ?: ""
                                    if (errorMsg.contains("Password", ignoreCase = true)) {
                                        if (viewModel.pdfPassword.isNotEmpty()) {
                                            // Si ya había puesto una contraseña y falló, es incorrecta
                                            viewModel.isPasswordIncorrect = true
                                        }
                                        // Mostrar el diálogo
                                        viewModel.showPasswordDialog = true
                                    }
                                }
                                onLoad { numberOfPages ->
                                    backColor = Color.LightGray
                                    viewModel.totalPages = this@pdfViewer.pageCount
                                    viewModel.initFromView(this@pdfViewer)
                                }
                                load()
                            }
                        }
                    },
                    update = { view ->
                        // Jetpack Compose ejecuta este bloque automáticamente cada vez que los estados del ViewModel cambian
                        view.setNightMode(viewModel.darkMode)

                        // Manejo de saltos de pagina
                        val targetPage = viewModel.pageJumpRequest
                        if (targetPage >= 0) {
                            if (view.zoom != 1.0f) view.resetZoomWithAnimation()
                            view.jumpTo(targetPage)
                            viewModel.pageJumpReset()
                        }

                        // Al leer aqui las variables Compose rastrea su estado
                        val seachEmpty = viewModel.searchResults.isEmpty()
                        val dragging = viewModel.isDraggingScrollHandle
                        val showlinks = viewModel.showLinks

                        view.invalidate()
                    }
                )
            }
            ContextMenu(viewModel)
        }
    }
}

@Composable
fun TopIconButton(onClick: () -> Unit, imageVector: ImageVector, contentDescription: String, isActive: Boolean) {
    IconButton(onClick = onClick
    ) {
        Icon(
            imageVector,
            contentDescription,
            tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
        )
    }
}

@Composable
fun ContextMenu(viewModel: MainModel) {
    val density = LocalDensity.current
    DropdownMenu(
        expanded = viewModel.showContextMenu,
        onDismissRequest = { viewModel.showContextMenu = false },
        offset = with(density) {
            androidx.compose.ui.unit.DpOffset(
                x = viewModel.menuOffset.x.toDp(),
                y = viewModel.menuOffset.y.toDp()
            )
        }
    ) {
        val activity = LocalActivity.current
        val itemModifier = Modifier.fillMaxWidth().requiredHeightIn(max = 40.dp)
        DropdownMenuItem(
            modifier = itemModifier,
            text = { Text(stringResource(id = R.string.context_menu_goto_page)) },
            enabled = true,
            onClick = {
                viewModel.showContextMenu = false
                viewModel.showJumpDialog()
            },
            leadingIcon = {
                Icon(Icons.AutoMirrored.Default.Forward, null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        )
        DropdownMenuItem(
            modifier = itemModifier,
            text = { Text(stringResource(id = R.string.context_menu_show_links)) },
            enabled = true,
            onClick = {
                viewModel.showContextMenu = false
                viewModel.showLinks = !viewModel.showLinks
            },
            leadingIcon = {
                Icon(Icons.Default.Link, null,
                    tint = if (viewModel.showLinks) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                )
            }
        )
        DropdownMenuItem(
            modifier = itemModifier,
            text = { Text(stringResource(id = R.string.context_menu_backward)) },
            enabled = viewModel.linksBkRecord.isNotEmpty(),
            onClick = {
                viewModel.showContextMenu = false
                viewModel.jumpToPrevLink()
            },
            leadingIcon = {
                Icon(Icons.AutoMirrored.Filled.Undo, null,
                    tint = if (viewModel.linksBkRecord.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                )
            }
        )
        DropdownMenuItem(
            modifier = itemModifier,
            text = { Text(stringResource(id = R.string.context_menu_forward)) },
            enabled = viewModel.linksFwRecord.isNotEmpty(),
            onClick = {
                viewModel.showContextMenu = false
                viewModel.jumpToNextLink()
            },
            leadingIcon = {
                Icon(Icons.AutoMirrored.Filled.Redo, null,
                    tint = if (viewModel.linksFwRecord.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                )
            }
        )
        DropdownMenuItem(
            modifier = itemModifier,
            text = { Text(stringResource(id = R.string.context_menu_exit_fullscreen)) },
            enabled = viewModel.isFullscreen,
            onClick = {
                viewModel.showContextMenu = false
                viewModel.isFullscreen = false
            },
            leadingIcon = {
                Icon(Icons.Default.FullscreenExit, null,
                    tint = if (viewModel.isFullscreen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                )
            }
        )
        HorizontalDivider()
        DropdownMenuItem(
            modifier = itemModifier,
            text = { Text(stringResource(id = R.string.context_menu_close)) },
            enabled = true,
            onClick = {
                viewModel.showContextMenu = false
                viewModel.closeAll()
                if (viewModel.exitOnGoBack && viewModel.externallyOpenned) activity?.finishAffinity()
            },
            leadingIcon = {
                Icon(Icons.Default.Clear, null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        )
    }
}
