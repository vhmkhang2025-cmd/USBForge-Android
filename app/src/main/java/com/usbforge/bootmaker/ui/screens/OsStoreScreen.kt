package com.usbforge.bootmaker.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.usbforge.bootmaker.model.ByteFormat
import com.usbforge.bootmaker.model.DownloadStatus
import com.usbforge.bootmaker.model.DownloadTaskState
import com.usbforge.bootmaker.model.OsCatalogItem
import com.usbforge.bootmaker.ui.components.SkeletonCard
import com.usbforge.bootmaker.ui.components.StatusPill
import com.usbforge.bootmaker.ui.theme.ForgeAmber
import com.usbforge.bootmaker.ui.theme.ForgeCrimson
import com.usbforge.bootmaker.ui.theme.ForgeEmerald
import com.usbforge.bootmaker.ui.theme.MonoTabularStyle

@Composable
fun OsStoreScreen(
    catalog: List<OsCatalogItem>,
    catalogSource: String,
    tasks: Map<String, DownloadTaskState>,
    isExpanded: Boolean,
    onRefreshCatalog: () -> Unit,
    onStartOrResume: (OsCatalogItem) -> Unit,
    onPause: (String) -> Unit
) {
    val context = LocalContext.current
    val categories = listOf("All", "Linux", "Windows", "Rescue")
    var selectedCategory by remember { mutableStateOf("All") }

    val filtered = remember(catalog, selectedCategory) {
        if (selectedCategory == "All") catalog
        else catalog.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("OS ISO Store", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Catalog source: $catalogSource",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRefreshCatalog) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh OS catalog")
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) }
                )
            }
        }

        if (catalog.isEmpty()) {
            repeat(3) { SkeletonCard(heightDp = 112) }
        } else {
            LazyVerticalGrid(
                columns = if (isExpanded) GridCells.Fixed(2) else GridCells.Fixed(1),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { item ->
                    val task = tasks[item.id]
                    OsCatalogCard(
                        item = item,
                        task = task,
                        onStartOrResume = { onStartOrResume(item) },
                        onPause = { onPause(item.id) },
                        onOpenOfficial = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.officialPageUrl)))
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun OsCatalogCard(
    item: OsCatalogItem,
    task: DownloadTaskState?,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onOpenOfficial: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusPill(text = item.arch, color = MaterialTheme.colorScheme.primary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(text = item.version, color = MaterialTheme.colorScheme.secondary)
                StatusPill(text = ByteFormat.humanReadable(item.sizeBytes), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Text(
                item.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (task != null && task.status != DownloadStatus.IDLE) {
                LinearProgressIndicator(
                    progress = { task.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = when (task.status) {
                        DownloadStatus.COMPLETED -> ForgeEmerald
                        DownloadStatus.FAILED -> ForgeCrimson
                        DownloadStatus.PAUSED -> ForgeAmber
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "${task.status.name} · ${(task.progress * 100).toInt()}%",
                        style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize)
                    )
                    Text(
                        "${ByteFormat.humanReadable(task.speedBytesPerSec)}/s",
                        style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (item.isDirectDownloadAllowed && !item.downloadUrl.isNullOrBlank()) {
                    val isDownloading = task?.status == DownloadStatus.DOWNLOADING
                    Button(
                        onClick = if (isDownloading) onPause else onStartOrResume,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            if (isDownloading) Icons.Default.Pause else Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when (task?.status) {
                                DownloadStatus.DOWNLOADING -> "Pause"
                                DownloadStatus.PAUSED -> "Resume"
                                DownloadStatus.COMPLETED -> "Re-verify"
                                else -> "Download"
                            }
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenOfficial,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Official Portal")
                    }
                }
            }
        }
    }
}
