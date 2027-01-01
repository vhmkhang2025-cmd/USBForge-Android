package com.usbforge.bootmaker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.usbforge.bootmaker.core.AppConfig
import com.usbforge.bootmaker.model.ByteFormat
import com.usbforge.bootmaker.model.ImageSource
import com.usbforge.bootmaker.model.UsbTargetDevice
import com.usbforge.bootmaker.ui.theme.ForgeAmber
import com.usbforge.bootmaker.ui.theme.ForgeCrimson
import com.usbforge.bootmaker.ui.theme.MonoTabularStyle
import kotlinx.coroutines.delay

/**
 * 2-step destructive confirmation dialog:
 * Step 1: Type the exact USB label OR slide-to-confirm >= 95%.
 * Step 2: Short countdown timer before enabling the final Flash trigger.
 */
@Composable
fun ConfirmFlashDialog(
    source: ImageSource,
    target: UsbTargetDevice,
    dryRun: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var modeTab by remember { mutableIntStateOf(0) } // 0 = Slide, 1 = Type label
    var slideValue by remember { mutableFloatStateOf(0f) }
    var typedLabel by remember { mutableStateOf("") }
    var countdown by remember { mutableIntStateOf(AppConfig.CONFIRM_COUNTDOWN_SECONDS) }

    LaunchedEffect(Unit) {
        while (countdown > 0) {
            delay(1000L)
            countdown--
        }
    }

    val userConfirmed = if (modeTab == 0) {
        slideValue >= 0.95f
    } else {
        typedLabel.trim().equals(target.label, ignoreCase = true)
    }

    val readyToFlash = userConfirmed && countdown == 0

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        icon = {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint = if (dryRun) ForgeAmber else ForgeCrimson
            )
        },
        title = {
            Text(
                text = if (dryRun) "Confirm Safe DRY RUN Flash" else "Overwrite USB Target?",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (dryRun) {
                    InlineBanner(
                        message = "DRY_RUN_WRITE is enabled. No real sectors will be modified on hardware.",
                        tone = BannerTone.WARN
                    )
                } else {
                    InlineBanner(
                        message = "All existing data and partitions on '${target.label}' will be permanently erased.",
                        tone = BannerTone.ERROR
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Source: ${source.name}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Target: ${target.label} (${ByteFormat.humanReadable(target.capacityBytes)})",
                        style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize)
                    )
                    target.blockDevicePath?.let {
                        Text(
                            "Block node: $it",
                            style = MonoTabularStyle.copy(
                                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }

                TabRow(selectedTabIndex = modeTab) {
                    Tab(selected = modeTab == 0, onClick = { modeTab = 0 }) {
                        Text("Slide", modifier = Modifier.padding(vertical = 8.dp))
                    }
                    Tab(selected = modeTab == 1, onClick = { modeTab = 1 }) {
                        Text("Type Label", modifier = Modifier.padding(vertical = 8.dp))
                    }
                }

                if (modeTab == 0) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (slideValue >= 0.95f) "Confirmed" else "Slide right to unlock",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (slideValue >= 0.95f) ForgeAmber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${(slideValue * 100).toInt()}%",
                                style = MonoTabularStyle
                            )
                        }
                        Slider(
                            value = slideValue,
                            onValueChange = { slideValue = it },
                            colors = SliderDefaults.colors(
                                thumbColor = if (dryRun) ForgeAmber else ForgeCrimson,
                                activeTrackColor = if (dryRun) ForgeAmber else ForgeCrimson
                            )
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = typedLabel,
                        onValueChange = { typedLabel = it },
                        label = { Text("Type '${target.label}'") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (countdown > 0) {
                    Text(
                        text = "Safety lock releases in ${countdown}s…",
                        style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = readyToFlash,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (dryRun) ForgeAmber else ForgeCrimson,
                    contentColor = Color(0xFF0B1120)
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = if (countdown > 0) "Wait ${countdown}s"
                    else if (dryRun) "Start Dry Run"
                    else "Erase & Flash",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}
