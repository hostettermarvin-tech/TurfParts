package com.example.ui.pdf

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PdfDocumentInfo
import com.example.ui.components.formatFileSize
import com.example.ui.theme.DarkForestPrimary
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenContainer
import com.example.ui.theme.MonoStyles
import com.example.ui.theme.OnForestGreenContainer
import com.example.ui.theme.PdfViewerBorder
import com.example.ui.theme.PdfViewerCanvas
import com.example.ui.theme.PdfViewerChrome

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    state: PdfViewerUiState,
    onBack: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onSelectPage: (Int) -> Unit,
    onSelectDocument: (PdfDocumentInfo) -> Unit,
    onBuildShareIntent: () -> Intent?,
    onBuildExternalIntent: () -> Intent?,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var scale by remember(state.activeDocument?.id, state.currentPage) { mutableFloatStateOf(1f) }
    var offset by remember(state.activeDocument?.id, state.currentPage) { mutableStateOf(Offset.Zero) }
    var chromeVisible by remember { mutableStateOf(true) }
    var showPagePicker by remember { mutableStateOf(false) }
    var showPartsDrawer by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PdfViewerCanvas)
    ) {
        // Zoomable / Pannable PDF Page Surface
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(state.currentPage, state.activeDocument?.id) {
                    detectTapGestures(
                        onTap = { chromeVisible = !chromeVisible },
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.4f
                            }
                        }
                    )
                }
                .pointerInput(state.currentPage, state.activeDocument?.id) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = newScale
                        if (newScale > 1f) {
                            val maxPan = (newScale - 1f) * 600f
                            offset = Offset(
                                x = (offset.x + pan.x).coerceIn(-maxPan, maxPan),
                                y = (offset.y + pan.y).coerceIn(-maxPan * 1.4f, maxPan * 1.4f)
                            )
                        } else {
                            offset = Offset.Zero
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                state.errorMessage != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFFCA5A5),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = state.errorMessage,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                state.renderedBitmap != null -> {
                    Image(
                        bitmap = state.renderedBitmap.asImageBitmap(),
                        contentDescription = "PDF page ${state.currentPage + 1} of ${state.pageCount}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = if (chromeVisible) 76.dp else 12.dp,
                                bottom = if (chromeVisible) 96.dp else 12.dp,
                                start = 10.dp,
                                end = 10.dp
                            )
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                    )
                }
            }

            if (state.isLoading) {
                CircularProgressIndicator(
                    color = DarkForestPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        // Top Chrome Bar
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PdfViewerChrome.copy(alpha = 0.96f))
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("pdf_back_button")) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.activeDocument?.title ?: "PDF Parts Breakdown",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildString {
                            if (state.unitLabel.isNotBlank()) append("${state.unitLabel} Â· ")
                            append("Offline Ready")
                            state.activeDocument?.let { append(" Â· ${formatFileSize(it.fileSizeBytes)}") }
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFB5C7BA),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (state.unitParts.isNotEmpty()) {
                        IconButton(
                            onClick = { showPartsDrawer = true },
                            modifier = Modifier.testTag("pdf_parts_drawer_button")
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = "Quick Parts Reference", tint = ForestGreenContainer)
                        }
                    }
                    IconButton(onClick = {
                        onBuildShareIntent()?.let { intent ->
                            runCatching { context.startActivity(Intent.createChooser(intent, "Share PDF")) }
                                .onFailure { onShowMessage("Unable to share PDF") }
                        }
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share PDF", tint = Color.White)
                    }
                    IconButton(onClick = {
                        onBuildExternalIntent()?.let { intent ->
                            runCatching { context.startActivity(intent) }
                                .onFailure { onShowMessage("No external PDF app installed â€” use built-in viewer.") }
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open Externally", tint = Color.White)
                    }
                }

                // Multi-PDF switcher strip
                if (state.availableDocuments.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.availableDocuments, key = { it.id }) { doc ->
                            val selected = doc.id == state.activeDocument?.id
                            Surface(
                                onClick = { onSelectDocument(doc) },
                                color = if (selected) ForestGreen else PdfViewerCanvas,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, if (selected) ForestGreenContainer else PdfViewerBorder)
                            ) {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Navigation & Zoom Bar
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                shape = RoundedCornerShape(20.dp),
                color = PdfViewerChrome.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, PdfViewerBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onPrevPage,
                        enabled = state.currentPage > 0,
                        modifier = Modifier.testTag("pdf_prev_page")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.label_cd_prev_page),
                            tint = if (state.currentPage > 0) Color.White else Color.Gray
                        )
                    }

                    Surface(
                        onClick = { if (state.pageCount > 1) showPagePicker = true },
                        color = PdfViewerCanvas,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, PdfViewerBorder),
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (state.pageCount > 0) "Page ${state.currentPage + 1} / ${state.pageCount}" else "â€”",
                                style = MonoStyles.Metric,
                                color = Color.White
                            )
                        }
                    }

                    IconButton(
                        onClick = onNextPage,
                        enabled = state.currentPage < state.pageCount - 1,
                        modifier = Modifier.testTag("pdf_next_page")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.label_cd_next_page),
                            tint = if (state.currentPage < state.pageCount - 1) Color.White else Color.Gray
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            scale = (scale - 0.5f).coerceAtLeast(1f)
                            if (scale == 1f) offset = Offset.Zero
                        }) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out", tint = Color.White)
                        }
                        IconButton(onClick = {
                            scale = (scale + 0.6f).coerceAtMost(5f)
                        }) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in", tint = Color.White)
                        }
                        IconButton(onClick = { chromeVisible = false }) {
                            Icon(Icons.Rounded.Fullscreen, contentDescription = "Full screen", tint = ForestGreenContainer)
                        }
                    }
                }
            }
        }

        // Subtle restore pill when chrome is hidden
        if (!chromeVisible) {
            Surface(
                onClick = { chromeVisible = true },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp),
                shape = RoundedCornerShape(999.dp),
                color = PdfViewerChrome.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, PdfViewerBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = "Show controls", tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("${state.currentPage + 1}/${state.pageCount}", style = MonoStyles.Metric, color = Color.White)
                }
            }
        }
    }

    // Quick Page-Jump Thumbnail Sheet
    if (showPagePicker) {
        ModalBottomSheet(
            onDismissRequest = { showPagePicker = false },
            containerColor = PdfViewerChrome
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Jump to Page", style = MaterialTheme.typography.titleMedium, color = Color.White)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed((0 until state.pageCount).toList()) { idx, _ ->
                        val isCurrent = idx == state.currentPage
                        val thumb = state.thumbnails[idx]
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectPage(idx)
                                    showPagePicker = false
                                }
                                .padding(4.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .width(96.dp)
                                    .aspectRatio(0.77f),
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                border = BorderStroke(
                                    if (isCurrent) 3.dp else 1.dp,
                                    if (isCurrent) ForestGreenContainer else PdfViewerBorder
                                )
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = "Page ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("${idx + 1}", style = MonoStyles.UnitBadge, color = DarkForestPrimary)
                                    }
                                }
                            }
                            Text(
                                text = "Pg ${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCurrent) DarkForestPrimary else Color(0xFFB5C7BA),
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }

    // In-Viewer Parts Quick Reference Drawer
    if (showPartsDrawer) {
        ModalBottomSheet(
            onDismissRequest = { showPartsDrawer = false },
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Parts Quick Reference (${state.unitParts.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Tap copy to grab any OEM part number while viewing the diagram.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 380.dp)
                ) {
                    items(state.unitParts, key = { it.id }) { part ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(part.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "OEM: ${part.oemNumber}  Â·  Qty x${part.quantity}",
                                        style = MonoStyles.Metric,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("OEM Part Number", part.oemNumber))
                                    onShowMessage("Copied ${part.oemNumber}")
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy OEM number", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
