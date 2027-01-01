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
                text = "Shin ISO Mobile · USB Host Guide",
                style = MaterialTheme.typography.headlineSmall
            )
            InlineBanner(
                message = "Standard unrooted Android device required. Rooted phones are blocked for security.",
                tone = BannerTone.INFO
            )
            Text(
                text = "How USB Type-C access works on Android",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "Shin ISO Mobile connects to external USB Type-C drives using the official Android USB Host API " +
                    "and Storage Access Framework (SAF). Internal phone storage and system partitions are always hidden for safety.\n\n" +
                    "• Download Linux ISOs (DistroWatch) & Windows ISO Media links.\n" +
                    "• Inspect .ISO, .IMG, and .BIN/.CUE headers and verify SHA-256 checksums.\n" +
                    "• Note: Android's built-in sandbox restricts unrooted apps from writing raw boot sectors directly to /dev/block/sdX.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Got it")
            }
        }
    }
}
