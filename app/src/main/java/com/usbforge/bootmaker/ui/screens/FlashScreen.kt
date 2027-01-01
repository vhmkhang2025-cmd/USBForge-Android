package com.usbforge.bootmaker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.usbforge.bootmaker.model.ByteFormat
import com.usbforge.bootmaker.model.CapabilityMode
import com.usbforge.bootmaker.model.HashStatus
import com.usbforge.bootmaker.model.ImageSource
import com.usbforge.bootmaker.model.PartitionScheme
import com.usbforge.bootmaker.model.TargetFileSystem
import com.usbforge.bootmaker.model.UsbTargetDevice
import com.usbforge.bootmaker.model.WriteConfig
import com.usbforge.bootmaker.model.WriteMode
import com.usbforge.bootmaker.model.WritePhase
import com.usbforge.bootmaker.model.WriteProgress
import com.usbforge.bootmaker.ui.components.BannerTone
import com.usbforge.bootmaker.ui.components.InlineBanner
import com.usbforge.bootmaker.ui.components.PhaseStepper
import com.usbforge.bootmaker.ui.components.SkeletonCard
import com.usbforge.bootmaker.ui.components.SpeedSparkline
import com.usbforge.bootmaker.ui.components.StatusPill
import com.usbforge.bootmaker.ui.theme.ForgeAmber
import com.usbforge.bootmaker.ui.theme.ForgeCrimson
import com.usbforge.bootmaker.ui.theme.ForgeEmerald
import com.usbforge.bootmaker.ui.theme.MonoTabularStyle

@Composable
fun FlashScreen(
    source: ImageSource?,
    devices: List<UsbTargetDevice>,
    selectedTargetId: String?,
    capabilityMode: CapabilityMode,
    isScanningUsb: Boolean,
    writeConfig: WriteConfig,
    progress: WriteProgress,
    onPickSaf: () -> Unit,
    onLoadSampleUbuntu: () -> Unit,
    onLoadSampleBin: () -> Unit,
    onRefreshUsb: () -> Unit,
    onSelectTarget: (UsbTargetDevice) -> Unit,
    onAttachSimUsb: () -> Unit,
    onOpenPermissionInfo: () -> Unit,
    onSchemeChange: (PartitionScheme) -> Unit,
    onFsChange: (TargetFileSystem) -> Unit,
    onModeChange: (WriteMode) -> Unit,
    onVerifyToggle: (Boolean) -> Unit,
    onStartClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onReset: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(progress.phase) {
        if (progress.phase == WritePhase.COMPLETED) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        } else if (progress.phase == WritePhase.FAILED) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SourceCard(
            source = source,
            onPickSaf = onPickSaf,
            onLoadSampleUbuntu = onLoadSampleUbuntu,
            onLoadSampleBin = onLoadSampleBin
        )

        UsbTargetCard(
            devices = devices,
            selectedTargetId = selectedTargetId,
            capabilityMode = capabilityMode,
            isScanning = isScanningUsb,
            onRefreshUsb = onRefreshUsb,
            onSelectTarget = onSelectTarget,
            onAttachSimUsb = onAttachSimUsb,
            onOpenPermissionInfo = onOpenPermissionInfo
        )

        PartitionConfigCard(
            config = writeConfig,
            source = source,
            onSchemeChange = onSchemeChange,
            onFsChange = onFsChange,
            onModeChange = onModeChange,
            onVerifyToggle = onVerifyToggle
        )

        ActionStepperCard(
            source = source,
            target = devices.firstOrNull { it.id == selectedTargetId } ?: devices.firstOrNull(),
            progress = progress,
            dryRun = writeConfig.dryRun,
            onStartClick = onStartClick,
            onPause = onPause,
            onResume = onResume,
            onCancel = onCancel,
            onReset = onReset
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun SourceCard(
    source: ImageSource?,
    onPickSaf: () -> Unit,
    onLoadSampleUbuntu: () -> Unit,
    onLoadSampleBin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("1 · Image Source", style = MaterialTheme.typography.titleMedium)
                if (source != null) {
                    StatusPill(text = source.format.badge, color = MaterialTheme.colorScheme.primary)
                }
            }

            if (source == null) {
                Text(
                    "Select a local .iso, .img, or .bin file via Storage Access Framework (SAF).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPickSaf,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick File")
                    }
                    OutlinedButton(
                        onClick = onLoadSampleUbuntu,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Demo ISO")
                    }
                    OutlinedButton(
                        onClick = onLoadSampleBin,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Demo .BIN")
                    }
                }
            } else {
                Text(source.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    source.detectedKind.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = ByteFormat.humanReadable(source.sizeBytes),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    val hashColor = when (source.hashStatus) {
                        HashStatus.VERIFIED -> ForgeEmerald
                        HashStatus.MISMATCH -> ForgeCrimson
                        HashStatus.VERIFYING -> MaterialTheme.colorScheme.primary
                        else -> ForgeAmber
                    }
                    StatusPill(text = "SHA-256: ${source.hashStatus.label}", color = hashColor)
                }

                source.computedSha256?.let { sha ->
                    Text(
                        text = "SHA-256: ${sha.take(32)}…",
                        style = MonoTabularStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }

                source.warnings.forEach { warn ->
                    InlineBanner(
                        message = warn,
                        tone = if (source.isOpticalBinWarning) BannerTone.ERROR else BannerTone.WARN
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onPickSaf, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Change Source")
                    }
                }
            }
        }
    }
}

@Composable
fun UsbTargetCard(
    devices: List<UsbTargetDevice>,
    selectedTargetId: String?,
    capabilityMode: CapabilityMode,
    isScanning: Boolean,
    onRefreshUsb: () -> Unit,
    onSelectTarget: (UsbTargetDevice) -> Unit,
    onAttachSimUsb: () -> Unit,
    onOpenPermissionInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("2 · USB Type-C Target", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenPermissionInfo) {
                        Icon(
                            Icons.Default.Shield,
                            contentDescription = "USB Host & Root capability explanation",
                            tint = if (capabilityMode == CapabilityMode.ROOT_RAW_BLOCK) ForgeEmerald else ForgeAmber
                        )
                    }
                    IconButton(onClick = onRefreshUsb) {
                        Icon(Icons.Default.Refresh, contentDescription = "Rescan USB devices")
                    }
                }
            }

            StatusPill(
                text = capabilityMode.label,
                color = if (capabilityMode == CapabilityMode.ROOT_RAW_BLOCK) ForgeEmerald else ForgeAmber
            )

            if (isScanning) {
                SkeletonCard(heightDp = 78)
            } else if (devices.isEmpty()) {
                InlineBanner(
                    message = "No USB Type-C flash drive detected. Plug in an OTG drive or attach a simulated USB target for safe DRY_RUN testing.",
                    tone = BannerTone.INFO
                )
                OutlinedButton(
                    onClick = onAttachSimUsb,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Attach Simulated USB (32 GB)")
                }
            } else {
                devices.forEach { dev ->
                    val selected = dev.id == selectedTargetId || (selectedTargetId == null && dev == devices.first())
                    val borderColor = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTarget(dev) },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (selected) 0.7f else 0.35f)
                        ),
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(dev.label, style = MaterialTheme.typography.titleSmall)
                                StatusPill(
                                    text = if (dev.isSimulated) "SIMULATED" else dev.mountState,
                                    color = if (dev.isSimulated) ForgeAmber else ForgeEmerald
                                )
                            }
                            Text(
                                "${dev.vendorName} ${dev.productName} · VID:PID ${dev.vidPidFormatted}",
                                style = MonoTabularStyle.copy(
                                    fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            if (dev.capacityBytes > 0) {
                                val usedFrac = (dev.usedBytes.toFloat() / dev.capacityBytes.toFloat()).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { usedFrac },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Used: ${ByteFormat.humanReadable(dev.usedBytes)}",
                                        style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize)
                                    )
                                    Text(
                                        "Total: ${ByteFormat.humanReadable(dev.capacityBytes)}",
                                        style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize)
                                    )
                                }
                            }
                            if (dev.hasDataPartitions) {
                                InlineBanner(
                                    message = "Existing data partitions detected. Flashing will erase this drive.",
                                    tone = BannerTone.WARN
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PartitionConfigCard(
    config: WriteConfig,
    source: ImageSource?,
    onSchemeChange: (PartitionScheme) -> Unit,
    onFsChange: (TargetFileSystem) -> Unit,
    onModeChange: (WriteMode) -> Unit,
    onVerifyToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Partition & Write Mode", style = MaterialTheme.typography.titleMedium)

            Text("Partition Scheme", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PartitionScheme.entries.forEach { scheme ->
                    FilterChip(
                        selected = config.partitionScheme == scheme,
                        onClick = { onSchemeChange(scheme) },
                        label = { Text(scheme.name) }
                    )
                }
            }

            Text("Target File System", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TargetFileSystem.entries.forEach { fs ->
                    FilterChip(
                        selected = config.fileSystem == fs,
                        onClick = { onFsChange(fs) },
                        label = { Text(fs.label) }
                    )
                }
            }

            if (source?.exceedsFat32Limit == true && config.fileSystem == TargetFileSystem.FAT32) {
                InlineBanner(
                    message = "Warning: Source is >4 GB while target FS is FAT32. Switch to exFAT/NTFS or DD Raw mode.",
                    tone = BannerTone.WARN
                )
            }

            Text("Write Mode", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WriteMode.entries.forEach { mode ->
                    FilterChip(
                        selected = config.writeMode == mode,
                        onClick = { onModeChange(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Read-back Verification", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Detects fake-capacity or corrupted USB flash drives",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = config.verifyAfterWrite, onCheckedChange = onVerifyToggle)
            }
        }
    }
}

@Composable
fun ActionStepperCard(
    source: ImageSource?,
    target: UsbTargetDevice?,
    progress: WriteProgress,
    dryRun: Boolean,
    onStartClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunning = progress.phase in listOf(
        WritePhase.PREPARE_HASH,
        WritePhase.UNMOUNT_PARTITION,
        WritePhase.WRITE_BLOCKS,
        WritePhase.SYNC_VERIFY
    )
    val isPaused = progress.phase == WritePhase.PAUSED

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("3 · Flash & Live Stepper", style = MaterialTheme.typography.titleMedium)
                StatusPill(
                    text = if (dryRun) "DRY_RUN SAFE" else "LIVE WRITE",
                    color = if (dryRun) ForgeAmber else ForgeCrimson
                )
            }

            PhaseStepper(currentPhase = progress.phase)

            if (progress.phase != WritePhase.IDLE) {
                LinearProgressIndicator(
                    progress = { progress.overallProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = when (progress.phase) {
                        WritePhase.COMPLETED -> ForgeEmerald
                        WritePhase.FAILED -> ForgeCrimson
                        WritePhase.PAUSED -> ForgeAmber
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "${(progress.overallProgress * 100).toInt()}% · ${ByteFormat.humanReadable(progress.bytesProcessed)} / ${ByteFormat.humanReadable(progress.totalBytes)}",
                        style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize)
                    )
                    Text(
                        "ETA ${ByteFormat.formatEta(progress.etaSeconds)}",
                        style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize)
                    )
                }

                SpeedSparkline(
                    samplesMbPs = progress.speedHistoryMbPs,
                    lineColor = if (progress.phase == WritePhase.COMPLETED) ForgeEmerald else MaterialTheme.colorScheme.primary
                )

                val latestMb = progress.speedHistoryMbPs.lastOrNull() ?: 0f
                Text(
                    text = "Throughput: ${"%.1f".format(latestMb)} MB/s — ${progress.statusMessage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    progress.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isRunning || isPaused) {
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
                        colors = ButtonDefaults.buttonColors(containerColor = ForgeCrimson),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel")
                    }
                }
            } else if (progress.phase == WritePhase.COMPLETED || progress.phase == WritePhase.CANCELLED || progress.phase == WritePhase.FAILED) {
                Button(
                    onClick = onReset,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Start Another USB")
                }
            } else {
                Button(
                    onClick = onStartClick,
                    enabled = source != null && target != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (dryRun) "Review & Start Dry Run" else "Review & Flash USB",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
