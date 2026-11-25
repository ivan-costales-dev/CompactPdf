package com.ivandev.compactpdf

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.launch
import android.net.Uri
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.DrawerValue
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.Dp
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity


@Composable
fun MainScreen(viewModel: MainModel) {
    val activity = LocalActivity.current
    val hasActiveState = viewModel.isConfigScreen || viewModel.pdfUri != null || viewModel.pdfRaw != null
    val systemPadding = WindowInsets.navigationBars.asPaddingValues()
    BackHandler(enabled = hasActiveState) {
        when {
            // 1. Si está en configuración, vuelve al inicio
            viewModel.isConfigScreen -> {
                viewModel.isConfigScreen = false
            }
            // 2. Si hay un PDF abierto (externo o interno)
            viewModel.pdfUri != null || viewModel.pdfRaw != null -> {
                val shouldExit = viewModel.exitOnGoBack && viewModel.externallyOpenned
                viewModel.closeAll()
                if (shouldExit) {
                    activity?.finishAffinity()
                }
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.currentPage = 1
            viewModel.pdfUri = uri
        }
    }

    Scaffold(topBar = { TopBar(viewModel) }) { paddingValues ->
        if (viewModel.isConfigScreen) {
            ConfigScreen(viewModel, paddingValues)
        } else if (viewModel.pdfUri == null && viewModel.pdfRaw == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = stringResource(id = R.string.no_document_selected), style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(onClick = { filePickerLauncher.launch("application/pdf") }) {
                        Text(stringResource(id = R.string.select_pdf))
                    }
                }
            }
        } else {
            PdfScreen(
                viewModel = viewModel,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
    if (viewModel.showLanguageDialog) LanguageDialog(viewModel)
}

@Composable
fun PdfScreen(
    viewModel: MainModel,
    modifier: Modifier = Modifier
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var availableWidth by remember { mutableStateOf(0.dp) }
    val window = (context as? Activity)?.window
    val isDrawerOrPanelOpen = drawerState.isOpen || viewModel.isPanelPinned
    BackHandler(enabled = isDrawerOrPanelOpen) {
        if (viewModel.isPanelPinned) {
            viewModel.isPanelPinned = false
        }
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        }
    }

    LaunchedEffect(viewModel.isFullscreen) {
        window?.let { w ->
            val controller = WindowCompat.getInsetsController(w, w.decorView)
            if (viewModel.isFullscreen) {
                controller.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            }
        }
    }

    LaunchedEffect(viewModel.isPanelPinned) {
        if (viewModel.isPanelPinned) drawerState.close()
    }

    BoxWithConstraints(modifier = modifier) { availableWidth = maxWidth }

    val lateralPanel = @Composable {
        MainScreenLateralPanel(
            viewModel = viewModel,
            onCloseDrawer = { scope.launch { drawerState.close() } },
            modifier = Modifier.alpha(if (viewModel.isPanelPinned) 0.85f else 1f)
        )
    }

    val main = @Composable {
        MainScreenScaffold(
            viewModel = viewModel,
            availableWidth = availableWidth,
            drawerState = drawerState,
            scope = scope
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !viewModel.isPanelPinned && !viewModel.isInternalPdf,
        modifier = Modifier.windowInsetsPadding(WindowInsets.systemBars),
        drawerContent = {
            if (!viewModel.isPanelPinned) ModalDrawerSheet { lateralPanel() }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) { main() }
            if (viewModel.isPanelPinned) lateralPanel()
        }
    }

    if (viewModel.showJumpDialog) JumpPageDialog(viewModel)
    if (viewModel.showPasswordDialog) PasswordDialog(viewModel)
}

@Composable
fun JumpPageDialog(viewModel: MainModel) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = { viewModel.showJumpDialog = false },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = { Text(stringResource(id = R.string.dlg_page_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(id = R.string.dlg_page_info, viewModel.totalPages),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = viewModel.textJumpDialog,
                    onValueChange = { nuevoTexto ->
                        if (nuevoTexto.all { it.isDigit() }) {
                            viewModel.textJumpDialog = nuevoTexto
                            viewModel.infoAlertDlg = ""
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    placeholder = { Text(stringResource(id = R.string.dlg_page_holder, viewModel.currentPage)) },
                    modifier = Modifier.fillMaxWidth(),
                    isError = viewModel.infoAlertDlg.isNotEmpty()
                )
                Text ( text = viewModel.infoAlertDlg, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp) )
            }
        },
        confirmButton = {
            TextButton(onClick = { viewModel.jumpToDlgPage(context) }) { Text(stringResource(id = R.string.dlg_page_accept)) }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.showJumpDialog = false }) { Text(stringResource(id = R.string.dlg_page_cancel)) }
        }
    )
}

@Composable
fun PasswordDialog(viewModel: MainModel) {
    var passwordText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { viewModel.closeAll() },
        title = { Text(stringResource(id = R.string.dlg_password_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(id = R.string.dlg_password_info),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = passwordText,
                    textStyle = MaterialTheme.typography.titleLarge,
                    onValueChange = {
                        passwordText = it
                        viewModel.isPasswordIncorrect = false
                    },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    isError = viewModel.isPasswordIncorrect,
                    label = { Text(stringResource(id = R.string.dlg_password_holder)) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (viewModel.isPasswordIncorrect) {
                    Text(
                        text = stringResource(id = R.string.dlg_password_error),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                viewModel.pdfPassword = passwordText
                viewModel.showPasswordDialog = false
                viewModel.factoryKey++
            }) { Text(stringResource(id = R.string.dlg_password_open)) }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.closeAll() }) { Text(stringResource(id = R.string.dlg_password_cancel)) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar(viewModel: MainModel) {
    if (viewModel.pdfUri != null) return
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    val title = if (viewModel.isConfigScreen) stringResource(id = R.string.main_top_bar_config)
        else if (viewModel.isAboutScreen) stringResource(id = R.string.main_top_bar_about, version) else
        if (viewModel.isPrivacyScreen) stringResource(id = R.string.main_top_bar_privacy) else
        if (viewModel.isHelpScreen) stringResource(id = R.string.menu_help) else ""
    val color = if (viewModel.isConfigScreen || viewModel.isInternalPdf)
        MaterialTheme.colorScheme.surface else Color.Transparent
    TopAppBar(
        title = { Text(title, style = MaterialTheme.typography.bodyLarge) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = color),
        navigationIcon = {
            if (viewModel.isConfigScreen || viewModel.isInternalPdf) {
                IconButton(onClick = {
                    viewModel.isConfigScreen = false
                    viewModel.closeAll()
                }) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(id = R.string.main_top_bar_icon))
                }
            }
        },
        actions = {
            var showMenu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(id = R.string.main_top_bar_menu))
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(id = R.string.menu_config)) },
                        onClick = {
                            showMenu = false
                            viewModel.isConfigScreen = true
                            viewModel.closeAll()
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Settings, null)
                        }

                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(id = R.string.menu_privacy)) },
                        onClick = {
                            showMenu = false
                            viewModel.showPrivacyPdf()
                        },
                        leadingIcon = {
                            Icon(ImageVector.vectorResource(id = R.drawable.ic_shield_person), null)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(id = R.string.menu_about)) },
                        onClick = {
                            showMenu = false
                            viewModel.showAboutPdf()
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Info, null)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(id = R.string.menu_help)) },
                        onClick = {
                            showMenu = false
                            viewModel.showHelpPdf()
                        },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Default.Help, null)
                        }
                    )
                }
            }
        }
    )
}

@Composable
fun ConfigScreen(viewModel: MainModel, paddingValues: PaddingValues) {
    Box(modifier = Modifier
        .fillMaxSize()
        .padding(paddingValues)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(stringResource(id = R.string.config_general), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            ConfigSwitchRow(label = stringResource(id = R.string.config_general_exit_closing), checked = viewModel.exitOnGoBack) { viewModel.exitOnGoBack = it }
            ConfigSwitchRow(label = stringResource(id = R.string.config_general_standard_drag), checked = viewModel.drawerStandardUnfold) { viewModel.drawerStandardUnfold = it }

            Spacer(modifier = Modifier.height(32.dp))
            Text(stringResource(id = R.string.config_links), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            ConfigSwitchRow(label = stringResource(id = R.string.config_links_always_allow), checked = viewModel.alwaysAllowLinks) {
                viewModel.alwaysAllowLinks = it
                if (it) viewModel.alwaysHideLinks = false
            }
            ConfigSwitchRow(label = stringResource(id = R.string.config_links_always_hide), checked = viewModel.alwaysHideLinks) {
                viewModel.alwaysHideLinks = it
                if (it) viewModel.alwaysAllowLinks = false
            }
            ConfigSwitchRow(label = stringResource(id = R.string.config_links_disable_urls), checked = viewModel.disableUrlLinks) { viewModel.disableUrlLinks = it }

            Spacer(modifier = Modifier.height(32.dp))
            Text(stringResource(id = R.string.config_icons), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            ConfigSwitchRow(label = stringResource(id = R.string.config_icons_links), checked = viewModel.showIconLinks) { viewModel.showIconLinks = it }
            ConfigSwitchRow(label = stringResource(id = R.string.config_icons_backward), checked = viewModel.showIconUndo) { viewModel.showIconUndo = it }
            ConfigSwitchRow(label = stringResource(id = R.string.config_icons_forward), checked = viewModel.showIconRedo) { viewModel.showIconRedo = it }
            ConfigSwitchRow(label = stringResource(id = R.string.config_icons_dark_mode), checked = viewModel.showIconDarkMode) { viewModel.showIconDarkMode = it }
            ConfigSwitchRow(label = stringResource(id = R.string.config_icons_fullscreen), checked = viewModel.showIconFullscreen) { viewModel.showIconFullscreen = it }

            Spacer(modifier = Modifier.height(32.dp))
            Text(stringResource(id = R.string.config_language), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            FilledTonalButton(
                onClick = {
                    viewModel.showLanguageDialog = true
                }
            ) {
                Icon(
                    imageVector = Icons.Outlined.Language,
                    contentDescription = stringResource(id = R.string.config_language_change),
                    modifier = Modifier.size(ButtonDefaults.IconSize)
                )
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Text(stringResource(id = R.string.config_language_change))
            }
        }
    }
}

@Composable
fun ConfigSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                role = Role.Switch
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Switch(checked = checked, onCheckedChange = null, modifier = Modifier.scale(0.7f))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun LanguageDialog(viewModel: MainModel) {
    val context = LocalContext.current

    val idiomas = listOf(
        "" to stringResource(id = R.string.dlg_lang_default),
        "de" to "Deutsch",
        "en" to "English",
        "es" to "Español",
        "fr" to "Français",
        "it" to "Italiano"
    )

    val selectLanguage = { isoCode: String ->
        if (!viewModel.isDownloadingLanguage) {
            viewModel.changeLanguage(context, isoCode) {
                viewModel.showLanguageDialog = false
            }
        }
    }

    AlertDialog(
        // Evita cerrar el diálogo tocando fuera mientras se descarga
        onDismissRequest = {
            if (!viewModel.isDownloadingLanguage) viewModel.showLanguageDialog = false
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = { Text(stringResource(id = R.string.dlg_lang_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (viewModel.isDownloadingLanguage) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    )
                }

                idiomas.forEach { (isoCode, name) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !viewModel.isDownloadingLanguage) {
                                selectLanguage(isoCode)
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompositionLocalProvider(
                            LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                        ) {
                            RadioButton(
                                selected = viewModel.appLanguage == isoCode,
                                enabled = !viewModel.isDownloadingLanguage,
                                onClick = { selectLanguage(isoCode) }
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (viewModel.isDownloadingLanguage)
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                            else
                                MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                enabled = !viewModel.isDownloadingLanguage,
                onClick = { viewModel.showLanguageDialog = false }
            ) {
                Text(stringResource(id = R.string.dlg_page_cancel))
            }
        }
    )
}
