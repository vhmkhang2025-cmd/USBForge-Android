package com.usbforge.bootmaker.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
    tasks: Map<String, DownloadTaskState>,
    isExpanded: Boolean,
    onRefreshCatalog: () -> Unit,
    onStartOrResume: (OsCatalogItem) -> Unit,
    onPause: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf("Linux") }

    val filtered = remember(catalog, selectedCategory) {
        catalog.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("OS Store", style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (selectedCategory == "Linux") "Source: distrowatch.com"
                    else "Source: ISO Media Downloader",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRefreshCatalog) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh catalog")
            }
        }

        // Clean 2-source switch: Linux (DistroWatch) & Windows (ISO Media Downloader)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedCategory == "Linux",
                onClick = { selectedCategory = "Linux" },
                label = { Text("Linux · DistroWatch") }
            )
            FilterChip(
                selected = selectedCategory == "Windows",
                onClick = { selectedCategory = "Windows" },
                label = { Text("Windows · ISO Media") }
            )
        }

        // Quick browse button to open DistroWatch homepage or Windows Media portal
        OutlinedButton(
            onClick = {
                val url = if (selectedCategory == "Linux") {
                    "https://distrowatch.com/"
                } else {
                    "https://www.microsoft.com/software-download/windows11"
                }
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
        ) {
            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (selectedCategory == "Linux") "Browse all distros on distrowatch.com"
                else "Open Microsoft ISO Media Downloader"
            )
        }

        if (catalog.isEmpty()) {
            repeat(3) { SkeletonCard(heightDp = 96) }
        } else {
            LazyVerticalGrid(
                columns = if (isExpanded) GridCells.Fixed(2) else GridCells.Fixed(1),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { item ->
                    val task = tasks[item.id]
                    OsCardSimple(
                        item = item,
                        task = task,
                        onStartOrResume = { onStartOrResume(item) },
                        onPause = { onPause(item.id) },
                        onOpenSource = {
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
private fun OsCardSimple(
    item: OsCatalogItem,
    task: DownloadTaskState?,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onOpenSource: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${item.version} · ${ByteFormat.humanReadable(item.sizeBytes)}",
                        style = MonoTabularStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
                StatusPill(
                    text = if (item.category == "Linux") "DistroWatch" else "ISO Media",
                    color = MaterialTheme.colorScheme.primary
                )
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
                            .heightIn(min = 46.dp)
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
                                DownloadStatus.COMPLETED -> "Downloaded"
                                else -> "Download ISO"
                            }
                        )
                    }
                }

                OutlinedButton(
                    onClick = onOpenSource,
                    modifier = Modifier
                        .weight(if (item.isDirectDownloadAllowed) 0.7f else 1f)
                        .heightIn(min = 46.dp)
                ) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (item.category == "Linux") "DistroWatch" else "Open Portal")
                }
            }
        }
    }
}
