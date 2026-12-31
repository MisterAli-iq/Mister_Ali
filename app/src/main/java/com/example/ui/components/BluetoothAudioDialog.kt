package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsBluetooth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.viewmodel.BluetoothAudioDeviceUi

@Composable
fun BluetoothAudioDialog(
    devices: List<BluetoothAudioDeviceUi>,
    connectedDeviceName: String?,
    isBluetoothEnabled: Boolean = true,
    connectingDeviceId: String? = null,
    onToggleBluetooth: () -> Unit = {},
    onConnectDevice: (BluetoothAudioDeviceUi) -> Unit = {},
    onRenameDevice: (BluetoothAudioDeviceUi, String) -> Unit = { _, _ -> },
    onRefresh: () -> Unit,
    onOpenSystemBluetoothSettings: () -> Unit,
    onDismiss: () -> Unit,
    showUsageHint: Boolean = false,
    onDismissUsageHint: () -> Unit = {}
) {
    val customTheme = LocalCustomTheme.current
    val accent = customTheme.artistAccent
    val sortedDevices = remember(devices) {
        devices.sortedWith(
            compareByDescending<BluetoothAudioDeviceUi> { it.connectionCount }
                .thenByDescending { it.isConnected }
                .thenBy { it.name.lowercase() }
        )
    }
    var editingDeviceId by remember { mutableStateOf<String?>(null) }
    var editingDraftName by remember { mutableStateOf("") }

    val closeDialog: () -> Unit = {
        onDismissUsageHint()
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = closeDialog,
        containerColor = customTheme.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            !isBluetoothEnabled -> Icons.Default.BluetoothDisabled
                            connectedDeviceName != null -> Icons.Default.BluetoothConnected
                            else -> Icons.Default.BluetoothAudio
                        },
                        contentDescription = null,
                        tint = if (isBluetoothEnabled) accent else customTheme.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "أجهزة البلوتوث والصوت",
                        color = customTheme.textPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            !isBluetoothEnabled -> "البلوتوث متوقف حالياً"
                            connectedDeviceName != null -> "متصل الآن: $connectedDeviceName"
                            else -> "لا يوجد جهاز بلوتوث صوتي متصل حالياً"
                        },
                        color = if (isBluetoothEnabled && connectedDeviceName != null) Color(0xFF4CAF50) else customTheme.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("bluetooth_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "تحديث أجهزة البلوتوث",
                        tint = accent
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Direct Bluetooth Power Toggle Card
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isBluetoothEnabled) {
                            accent.copy(alpha = 0.10f)
                        } else {
                            customTheme.surfaceVariant
                        }
                    ),
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = if (isBluetoothEnabled) accent.copy(alpha = 0.55f) else customTheme.border
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isBluetoothEnabled) {
                                    Icons.Default.Bluetooth
                                } else {
                                    Icons.Default.BluetoothDisabled
                                },
                                contentDescription = null,
                                tint = if (isBluetoothEnabled) accent else customTheme.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isBluetoothEnabled) "البلوتوث مفعّل" else "البلوتوث متوقف",
                                color = customTheme.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onToggleBluetooth,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (isBluetoothEnabled) {
                                    Color(0xFFD32F2F).copy(alpha = 0.14f)
                                } else {
                                    accent
                                },
                                contentColor = if (isBluetoothEnabled) Color(0xFFD32F2F) else Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("bluetooth_power_toggle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PowerSettingsNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isBluetoothEnabled) "إيقاف" else "تشغيل",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                FeatureHintBanner(
                    hint = UsageHintType.BLUETOOTH_MANAGER,
                    visible = showUsageHint,
                    customTheme = customTheme,
                    onDismiss = onDismissUsageHint,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                if (sortedDevices.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = customTheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Headphones,
                                contentDescription = null,
                                tint = customTheme.textSecondary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isBluetoothEnabled) {
                                    "لم يتم العثور على سماعات أو أجهزة صوت مقترنة"
                                } else {
                                    "شغّل البلوتوث لعرض الأجهزة المقترنة والأكثر اتصالاً"
                                },
                                color = customTheme.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "اضغط على إعدادات بلوتوث النظام لاقتران سماعة أو مكبر صوت ثم حدّث القائمة.",
                                color = customTheme.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp)
                            .testTag("bluetooth_devices_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(sortedDevices, key = { it.id }) { device ->
                            val isEditing = editingDeviceId == device.id
                            val isConnecting = connectingDeviceId == device.id
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (device.isConnected) {
                                        accent.copy(alpha = 0.14f)
                                    } else {
                                        customTheme.surfaceVariant
                                    }
                                ),
                                border = BorderStroke(
                                    width = if (device.isConnected) 1.dp else 0.5.dp,
                                    color = if (device.isConnected) accent else customTheme.border
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bluetooth_device_card_${device.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (device.isConnected) {
                                                Icons.Default.BluetoothConnected
                                            } else {
                                                Icons.Default.Bluetooth
                                            },
                                            contentDescription = null,
                                            tint = if (device.isConnected) accent else customTheme.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = device.name,
                                                color = customTheme.textPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val subtitle = buildString {
                                                append(device.typeLabel)
                                                if (device.connectionCount > 0) {
                                                    append(" • اتصالات: ")
                                                    append(device.connectionCount)
                                                }
                                            }
                                            Text(
                                                text = subtitle,
                                                color = if (device.isConnected) Color(0xFF4CAF50) else customTheme.textSecondary,
                                                fontSize = 10.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        FilledTonalButton(
                                            onClick = { onConnectDevice(device) },
                                            enabled = !isConnecting,
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = when {
                                                    device.isConnected -> Color(0xFF4CAF50).copy(alpha = 0.16f)
                                                    else -> accent
                                                },
                                                contentColor = when {
                                                    device.isConnected -> Color(0xFF2E7D32)
                                                    else -> Color.White
                                                }
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("bluetooth_connect_button_${device.id}")
                                        ) {
                                            when {
                                                isConnecting -> {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(14.dp),
                                                        strokeWidth = 2.dp,
                                                        color = Color.White
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "جارٍ...",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1
                                                    )
                                                }
                                                device.isConnected -> {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = "متصل",
                                                        tint = Color(0xFF4CAF50),
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "متصل",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1
                                                    )
                                                }
                                                else -> {
                                                    Text(
                                                        text = "اتصال",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                if (isEditing) {
                                                    editingDeviceId = null
                                                    editingDraftName = ""
                                                } else {
                                                    editingDeviceId = device.id
                                                    editingDraftName = device.name
                                                }
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("bluetooth_rename_button_${device.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "تعديل اسم الجهاز",
                                                tint = accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    if (isEditing) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = editingDraftName,
                                                onValueChange = { editingDraftName = it },
                                                singleLine = true,
                                                placeholder = {
                                                    Text(
                                                        text = "اكتب اسم الجهاز",
                                                        fontSize = 12.sp,
                                                        color = customTheme.textSecondary
                                                    )
                                                },
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                                keyboardActions = KeyboardActions(
                                                    onDone = {
                                                        val trimmed = editingDraftName.trim()
                                                        if (trimmed.isNotBlank()) {
                                                            onRenameDevice(device, trimmed)
                                                            editingDeviceId = null
                                                            editingDraftName = ""
                                                        }
                                                    }
                                                ),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = accent,
                                                    unfocusedBorderColor = customTheme.border,
                                                    focusedTextColor = customTheme.textPrimary,
                                                    unfocusedTextColor = customTheme.textPrimary
                                                ),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("bluetooth_rename_input_${device.id}")
                                            )
                                            IconButton(
                                                onClick = {
                                                    val trimmed = editingDraftName.trim()
                                                    if (trimmed.isNotBlank()) {
                                                        onRenameDevice(device, trimmed)
                                                        editingDeviceId = null
                                                        editingDraftName = ""
                                                    }
                                                },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("bluetooth_rename_save_${device.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "حفظ الاسم",
                                                    tint = Color(0xFF4CAF50)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    editingDeviceId = null
                                                    editingDraftName = ""
                                                },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("bluetooth_rename_cancel_${device.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "إلغاء التعديل",
                                                    tint = customTheme.textSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onOpenSystemBluetoothSettings,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("bluetooth_system_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SettingsBluetooth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "إعدادات بلوتوث النظام",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = closeDialog,
                border = BorderStroke(0.8.dp, customTheme.border),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("bluetooth_dialog_close_button")
            ) {
                Text("إغلاق", color = customTheme.textPrimary, fontWeight = FontWeight.Bold)
            }
        },
        modifier = Modifier.testTag("bluetooth_audio_dialog")
    )
}
