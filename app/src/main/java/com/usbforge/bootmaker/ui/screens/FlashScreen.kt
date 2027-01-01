package com.usbforge.bootmaker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.usbforge.bootmaker.model.ByteFormat
import com.usbforge.bootmaker.model.CapabilityMode
import com.usbforge.bootmaker.model.ImageSource
import com.usbforge.bootmaker.model.UsbTargetDevice
import com.usbforge.bootmaker.model.WritePhase
import com.usbforge.bootmaker.model.WriteProgress
import com.usbforge.bootmaker.ui.components.BannerTone
import com.usbforge.bootmaker.ui.components.InlineBanner
import com.usbforge.bootmaker.ui.components.StatusPill
import com.usbforge.bootmaker.ui.theme.ForgeAmber
import com.usbforge.bootmaker.ui.theme.ForgeCrimson
import com.usbforge.bootmaker.ui.theme.ForgeEmerald
import com.usbforge.bootmaker.ui.theme.MonoTabularStyle

/**
 * Simple, iconic 3-step Balena Etcher-style flasher screen:
 *   [1. Flash from file]  →  [2. Select target]  →  [3. Flash!]
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashScreen(
    source: ImageSource?,
    devices: List<UsbTargetDevice>,
    selectedTarget: UsbTargetDevice?,
    capabilityMode: CapabilityMode,
    verifyAfterWrite: Boolean,
    dryRun: Boolean,
    progress: WriteProgress,
    isExpanded: Boolean,
    onPickSaf: () -> Unit,
    onGoToStore: () -> Unit,
    onRefreshUsb: () -> Unit,
    onSelectTarget: (UsbTargetDevice) -> Unit,
    onAttachSimUsb: () -> Unit,
    onOpenPermissionInfo: () -> Unit,
    onVerifyToggle: (Boolean) -> Unit,
    onStartClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onReset: () -> Unit
) {
    var showTargetSheet by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    val isFlashing = progress.phase in listOf(
        WritePhase.PREPARE_HASH,
        WritePhase.UNMOUNT_PARTITION,
        WritePhase.WRITE_BLOCKS,
        WritePhase.SYNC_VERIFY,
        WritePhase.PAUSED
    )

    LaunchedEffect(progress.phase) {
        if (progress.phase == WritePhase.COMPLETED || progress.phase == WritePhase.FAILED) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = if (isExpanded) Alignment.Center else Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Subtle capability pill bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = if (dryRun) "DRY RUN · SAFE" else "LIVE WRITE",
                    color = if (dryRun) ForgeAmber else ForgeCrimson
                )
                TextButton(onClick = onOpenPermissionInfo) {
                    Icon(
                        Icons.Default.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (capabilityMode == CapabilityMode.ROOT_RAW_BLOCK) ForgeEmerald else ForgeAmber
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (capabilityMode == CapabilityMode.ROOT_RAW_BLOCK) "Root Ready" else "Non-Root Info",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (isFlashing || progress.phase == WritePhase.COMPLETED || progress.phase == WritePhase.FAILED || progress.phase == WritePhase.CANCELLED) {
                EtcherProgressCard(
                    sourceName = source?.name ?: "image",
                    targetLabel = selectedTarget?.label ?: "USB",
                    progress = progress,
                    onPause = onPause,
                    onResume = onResume,
                    onCancel = onCancel,
                    onReset = onReset
                )
            } else {
                // Main 3-step Etcher workflow
                if (isExpanded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EtcherStepCard(
                            icon = Icons.Default.Description,
                            stepTitle = source?.name ?: "Flash from file",
                            subtitle = source?.let { "${it.format.badge} · ${ByteFormat.humanReadable(it.sizeBytes)}" }
                                ?: "Select .ISO, .IMG, or .BIN",
                            actionLabel = if (source == null) "Select image" else "Change",
                            isReady = source != null,
                            onAction = onPickSaf,
                            secondaryLabel = "OS Store",
                            onSecondary = onGoToStore,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Default.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline
                        )
                        EtcherStepCard(
                            icon = Icons.Default.Usb,
                            stepTitle = selectedTarget?.label ?: "Select target",
                            subtitle = selectedTarget?.let {
                                "${ByteFormat.humanReadable(it.capacityBytes)} · ${it.vidPidFormatted}"
                            } ?: "USB Type-C drive",
                            actionLabel = if (selectedTarget == null) "Select target" else "Change",
                            isReady = selectedTarget != null,
                            onAction = { showTargetSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Default.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline
                        )
                        EtcherFlashCard(
                            enabled = source != null && selectedTarget != null,
                            dryRun = dryRun,
                            onFlash = onStartClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    EtcherStepCard(
                        icon = Icons.Default.Description,
                        stepTitle = source?.name ?: "Flash from file",
                        subtitle = source?.let { "${it.format.badge} · ${ByteFormat.humanReadable(it.sizeBytes)}" }
                            ?: "Select .ISO, .IMG, or .BIN",
                        actionLabel = if (source == null) "Select image" else "Change",
                        isReady = source != null,
                        onAction = onPickSaf,
                        secondaryLabel = "Download OS",
                        onSecondary = onGoToStore,
                        modifier = Modifier.fillMaxWidth()
                    )
                    EtcherStepCard(
                        icon = Icons.Default.Usb,
                        stepTitle = selectedTarget?.label ?: "Select target",
                        subtitle = selectedTarget?.let {
                            "${ByteFormat.humanReadable(it.capacityBytes)} · ${it.vidPidFormatted}"
                        } ?: "Plug in USB Type-C drive",
                        actionLabel = if (selectedTarget == null) "Select target" else "Change",
                        isReady = selectedTarget != null,
                        onAction = { showTargetSheet = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = onStartClick,
                        enabled = source != null && selectedTarget != null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (dryRun) "Flash! (Safe Dry Run)" else "Flash!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Inline warnings only when relevant (keeps the UI ultra clean!)
                source?.warnings?.forEach { warn ->
                    InlineBanner(
                        message = warn,
                        tone = if (source.isOpticalBinWarning) BannerTone.ERROR else BannerTone.WARN
                    )
                }

                // Single essential option
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Verify after write", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Check written blocks to detect faulty USB drives",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = verifyAfterWrite, onCheckedChange = onVerifyToggle)
                    }
                }
            }
        }
    }

    if (showTargetSheet) {
        ModalBottomSheet(onDismissRequest = { showTargetSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Select USB Target", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onRefreshUsb) {
                        Icon(Icons.Default.Refresh, contentDescription = "Rescan USB")
                    }
                }

                if (devices.isEmpty()) {
                    InlineBanner(
                        message = "No USB Type-C drive detected. Internal phone storage is hidden for safety.",
                        tone = BannerTone.INFO
                    )
                } else {
                    devices.forEach { dev ->
                        val isSelected = selectedTarget?.id == dev.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectTarget(dev)
                                    showTargetSheet = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Usb, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${ByteFormat.humanReadable(dev.capacityBytes)} · ${dev.vidPidFormatted}" +
                                            if (dev.isSimulated) " · SIMULATED" else "",
                                        style = MonoTabularStyle.copy(
                                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ForgeEmerald)
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        onAttachSimUsb()
                        showTargetSheet = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Use Simulated USB (32 GB · Dry Run)")
                }
            }
        }
    }
}

@Composable
private fun EtcherStepCard(
    icon: ImageVector,
    stepTitle: String,
    subtitle: String,
    actionLabel: String,
    isReady: Boolean,
    onAction: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            if (isReady) 1.5.dp else 1.dp,
            if (isReady) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = stepTitle,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MonoTabularStyle.copy(
                    fontSize = MaterialTheme.typography.labelSmall.fontSize,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(actionLabel)
            }
            if (secondaryLabel != null && onSecondary != null) {
                TextButton(onClick = onSecondary) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(secondaryLabel)
                }
            }
        }
    }
}

@Composable
private fun EtcherFlashCard(
    enabled: Boolean,
    dryRun: Boolean,
    onFlash: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(38.dp)
            )
            Text("Ready to flash", style = MaterialTheme.typography.titleMedium)
            Text(
                if (dryRun) "Safe DRY RUN mode" else "Raw USB block write",
                style = MaterialTheme.typography.labelSmall,
                color = if (dryRun) ForgeAmber else ForgeCrimson
            )
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = onFlash,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Flash!", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EtcherProgressCard(
    sourceName: String,
    targetLabel: String,
    progress: WriteProgress,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onReset: () -> Unit
) {
    val isDone = progress.phase == WritePhase.COMPLETED
    val isFailed = progress.phase == WritePhase.FAILED
    val isCancelled = progress.phase == WritePhase.CANCELLED
    val isPaused = progress.phase == WritePhase.PAUSED
    val accent = when {
        isDone -> ForgeEmerald
        isFailed -> ForgeCrimson
        isPaused -> ForgeAmber
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = when {
                    isDone -> "Flash Complete!"
                    isFailed -> "Flash Failed"
                    isCancelled -> "Cancelled"
                    isPaused -> "Paused"
                    else -> progress.phase.label
                },
                style = MaterialTheme.typography.headlineSmall,
                color = accent
            )
            Text(
                "$sourceName → $targetLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            LinearProgressIndicator(
                progress = { progress.overallProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
                color = accent
            )

            val latestMb = progress.speedHistoryMbPs.lastOrNull() ?: 0f
            Text(
                "${(progress.overallProgress * 100).toInt()}%  ·  ${"%.1f".format(latestMb)} MB/s  ·  ETA ${ByteFormat.formatEta(progress.etaSeconds)}",
                style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize)
            )
            Text(
                progress.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (isDone || isFailed || isCancelled) {
                Button(
                    onClick = onReset,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Flash Another")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = if (isPaused) onResume else onPause,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (isPaused) "Resume" else "Pause")
                    }
                    Button(
                        onClick = onCancel,
                        colors = ButtonDefaults.buttonColors(containerColor = ForgeCrimson, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel")
                    }
                }
            }
        }
    }
}
