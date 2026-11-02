package com.ivandev.compactpdf

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.ui.res.stringResource


@Composable
fun MainScreenLateralPanel(
    viewModel: MainModel,
    onCloseDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.width(350.dp).fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 4.dp), // Margen mínimo a la derecha para el botón de Pin
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tabs = listOf(DrawerMode.Index, DrawerMode.Search)
                val selectedTabIndex = tabs.indexOf(viewModel.drawerMode)

                // El TabRow ocupa todo el espacio disponible a la izquierda gracias al weight(1f)
                TabRow(
                    selectedTabIndex = if (selectedTabIndex != -1) selectedTabIndex else 0,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                ) {
                    tabs.forEachIndexed { index, mode ->
                        val esIndice = mode == DrawerMode.Index
                        val estaSeleccionado = viewModel.drawerMode == mode

                        Tab(
                            selected = estaSeleccionado,
                            onClick = { viewModel.drawerMode = mode },
                            icon = {
                                Icon(
                                    imageVector = if (esIndice) Icons.Default.FormatListNumbered else Icons.Default.Search,
                                    contentDescription = stringResource(id = if (esIndice) R.string.panel_index else R.string.panel_search),
                                    modifier = Modifier.size(24.dp),
                                    tint = if (estaSeleccionado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                )
                            }
                        )
                    }
                }

                TopIconButton(  // Icono pantalla completa
                    onClick = { viewModel.switchFullScreen() },
                    imageVector = Icons.Default.Fullscreen,
                    contentDescription = stringResource(id = R.string.panel_icon_fullscreen),
                    isActive = viewModel.isFullscreen
                )

                IconButton(onClick = {  // Icono pin
                    viewModel.isPanelPinned = !viewModel.isPanelPinned
                }) {
                    Icon(
                        Icons.Default.PushPin,
                        contentDescription = stringResource(id = R.string.panel_icon_pin),
                        tint = if (viewModel.isPanelPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                }
            }

            HorizontalDivider()

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (viewModel.drawerMode == DrawerMode.Index) {
                    IndexTabContent(viewModel = viewModel, onCloseDrawer = onCloseDrawer)
                } else {
                    SearchTabContent(viewModel = viewModel, onCloseDrawer = onCloseDrawer)
                }
            }
        }
    }
}

@Composable
private fun IndexTabContent(viewModel: MainModel, onCloseDrawer: () -> Unit) {
    val context = LocalContext.current
    Column {
        if (viewModel.indexContent.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(id = R.string.panel_index_not_available))
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                items(viewModel.indexContent, key = { it.path }) { item ->
                    val rotacion by animateFloatAsState(targetValue = if (item.isExpanded) 90f else 0f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.jumpToPage(item.pageIndex)
                                if (!viewModel.isPanelPinned) onCloseDrawer()
                            }
                            .padding(
                                start = (8 + (item.level * 10)).dp,
                                end = 8.dp,
                                top = 5.dp,
                                bottom = 5.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(width = 26.dp, height = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.hasChilds) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .rotate(rotacion)
                                        .clickable { viewModel.switchNode(context,item) }
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Circle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(6.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${item.pageIndex + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTabContent(viewModel: MainModel, onCloseDrawer: () -> Unit) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val realizarBusqueda = {
                if (viewModel.searchQuery.isNotBlank()) {
                    keyboardController?.hide()
                    viewModel.clearSearch()
                    viewModel.pdfUri?.let {
                        viewModel.performSearch(
                            context,
                            it,
                            viewModel.searchQuery
                        )
                    }
                }
            }
            OutlinedTextField(
                enabled = viewModel.isAndroid15orHigher,
                value = viewModel.searchQuery,
                onValueChange = { viewModel.searchQuery = it },
                placeholder = { Text(stringResource(id = R.string.panel_search_holder)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(onSearch = { realizarBusqueda() }),
                modifier = Modifier.weight(1f),
                trailingIcon = {
                    if (viewModel.searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            viewModel.searchQuery = ""
                            viewModel.clearSearch()
                        }) {
                            Icon(Icons.Default.Close, null)
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.width(1.dp))
            IconButton(
                onClick = realizarBusqueda,
                enabled = viewModel.searchQuery.isNotBlank()
            )
            {
                Icon(
                    Icons.Default.Check,
                    null,
                    tint = if (viewModel.searchQuery.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(
                        alpha = 0.3f
                    )
                )
            }
        }
        if (viewModel.isSearching) {
            LinearProgressIndicator(
                progress = { viewModel.searchProgress },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
        } else {
            HorizontalDivider(modifier = Modifier.padding(top = 1.dp))
        }
        if (viewModel.searchResults.isEmpty() && viewModel.searchEnd || !viewModel.isAndroid15orHigher) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(16.dp),
                contentAlignment = Alignment.Center
            ) { Text(stringResource(if (viewModel.isAndroid15orHigher) R.string.panel_search_not_found else R.string.panel_search_android_version)) }
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val paginasUnicas = viewModel.searchResults.keys.sorted()
                items(paginasUnicas, key = { it }) { indexPagina ->
                    val coincidenciasEnPagina = viewModel.searchResults[indexPagina] ?: emptyList()
                    val totalCoincidenciasEnPagina = coincidenciasEnPagina.size
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            viewModel.jumpToPage(indexPagina)
                            if (!viewModel.isPanelPinned) onCloseDrawer()
                        }.padding(horizontal = 24.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Search,
                            null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(id = R.string.panel_search_page, indexPagina + 1),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        val txt = stringResource(id = if (totalCoincidenciasEnPagina == 1) R.string.panel_search_result else R.string.panel_search_results)
                        Text(
                            text = "($totalCoincidenciasEnPagina $txt)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp).alpha(0.4f))
                }
            }
        }
    }
}
