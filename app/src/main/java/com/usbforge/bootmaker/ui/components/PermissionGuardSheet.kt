package com.usbforge.bootmaker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.usbforge.bootmaker.model.CapabilityMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionGuardSheet(
    mode: CapabilityMode,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "USB Host & Root Capability Guard",
                style = MaterialTheme.typography.headlineSmall
            )
            InlineBanner(
                message = "Current device mode: ${mode.label}",
                tone = if (mode == CapabilityMode.ROOT_RAW_BLOCK) BannerTone.SUCCESS else BannerTone.WARN
            )
            Text(
                text = "Why Android restricts raw USB sector writes",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "Standard Android apps can inspect USB Type-C mass storage metadata through the USB Host API, " +
                    "but cannot write raw sectors directly to /dev/block/sdX without root permissions. " +
                    "To protect your phone or tablet, USB Forge always blocks and hides internal partitions " +
                    "(mmcblk, nvme, ufs, dm-, loop, and system nodes).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "• Non-Root / Limited Mode: Download OS ISOs, verify SHA-256/MD5 checksums, detect .cue/.bin optical images, and safely rehearse flashing with DRY_RUN_WRITE.\n" +
                    "• Root / Raw Block Mode: Unmount external /dev/block/sdX cleanly and write DD/IMG/ISO hybrid images with fsync and read-back verification.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Understood")
            }
        }
    }
}
