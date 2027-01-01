package com.usbforge.bootmaker.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.usbforge.bootmaker.model.ByteFormat
import com.usbforge.bootmaker.model.FlashSessionSummary
import com.usbforge.bootmaker.model.LogEntry
import com.usbforge.bootmaker.model.LogLevel
import com.usbforge.bootmaker.ui.components.StatusPill
import com.usbforge.bootmaker.ui.theme.ForgeAmber
import com.usbforge.bootmaker.ui.theme.ForgeCrimson
import com.usbforge.bootmaker.ui.theme.ForgeEmerald
import com.usbforge.bootmaker.ui.theme.MonoTabularStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogsScreen(
    entries: List<LogEntry>,
    filterLevel: LogLevel?,
    searchQuery: String,
    lastSummary: FlashSessionSummary?,
    onFilterChange: (LogLevel?) -> Unit,
    onSearchChange: (String) -> Unit,
    onFormatText: (List<LogEntry>) -> String,
    onExportTxt: () -> Unit
) {
    val context = LocalContext.current
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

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
            Text("Logs & Diagnostics", style = MaterialTheme.typography.headlineSmall)
            Text(
                "${entries.size} lines",
                style = MonoTabularStyle.copy(
                    fontSize = MaterialTheme.typography.labelSmall.fontSize,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }

        if (lastSummary != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ForgeEmerald.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Last Session Summary", style = MaterialTheme.typography.titleSmall)
                        StatusPill(
                            text = if (lastSummary.dryRun) "DRY RUN OK" else "VERIFIED",
                            color = ForgeEmerald
                        )
                    }
                    Text(
                        "${lastSummary.sourceName} → ${lastSummary.targetLabel}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "${ByteFormat.humanReadable(lastSummary.sizeBytes)} · ${lastSummary.durationSeconds}s · Avg ${"%.1f".format(lastSummary.avgSpeedMbPs)} MB/s",
                        style = MonoTabularStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search logs…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = filterLevel == null,
                onClick = { onFilterChange(null) },
                label = { Text("ALL") }
            )
            LogLevel.entries.forEach { lvl ->
                FilterChip(
                    selected = filterLevel == lvl,
                    onClick = { onFilterChange(if (filterLevel == lvl) null else lvl) },
                    label = { Text(lvl.tag) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val text = onFormatText(entries)
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("USB Forge Logs", text))
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy All")
            }
            OutlinedButton(
                onClick = onExportTxt,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export .txt")
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(entries.asReversed(), key = { it.id }) { entry ->
                val badgeColor = when (entry.level) {
                    LogLevel.INFO -> MaterialTheme.colorScheme.primary
                    LogLevel.WARN -> ForgeAmber
                    LogLevel.ERR -> ForgeCrimson
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = timeFmt.format(Date(entry.timestampMs)),
                        style = MonoTabularStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Text(
                        text = "[${entry.level.tag}]",
                        style = MonoTabularStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            color = badgeColor
                        )
                    )
                    Text(
                        text = "${entry.source}: ${entry.message}",
                        style = MonoTabularStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
