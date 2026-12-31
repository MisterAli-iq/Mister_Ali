package com.example.ui.addons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.addons.AppAddonId
import com.example.addons.VaultMediaItem
import com.example.data.local.RealMediaThumbnail
import com.example.security.BiometricAuthHelper
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeRed

@Composable
fun PrivateVaultDialog(
    hasPinConfigured: Boolean,
    vaultItems: List<VaultMediaItem>,
    biometricEnabled: Boolean = true,
    onToggleBiometric: (Boolean) -> Unit = {},
    onVerifyPin: (String) -> Boolean,
    onCreatePin: (String) -> Boolean,
    onPlayVaultItem: (VaultMediaItem) -> Unit,
    onRestoreVaultItem: (VaultMediaItem) -> Unit,
    onDeleteVaultItem: (VaultMediaItem) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    val accentStart = AppAddonId.PRIVATE_VAULT.accentStartColor
    val accentEnd = AppAddonId.PRIVATE_VAULT.accentEndColor
    val isBiometricHardwareReady = remember(context) { BiometricAuthHelper.isBiometricAvailable(context) }
    val canUnlockWithBiometric = hasPinConfigured && biometricEnabled && isBiometricHardwareReady

    var isUnlocked by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var firstCreatedPin by remember { mutableStateOf<String?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }

    val triggerVaultBiometric: () -> Unit = {
        pinError = null
        BiometricAuthHelper.authenticate(
            context = context,
            title = "فتح الخزنة المخفية بالبصمة",
            subtitle = "تحقّق ببصمتك للوصول الفوري إلى ملفاتك الخاصة",
            negativeButtonText = "استخدام رمز PIN",
            onSuccess = {
                pinInput = ""
                pinError = null
                isUnlocked = true
            },
            onError = { err -> pinError = err }
        )
    }

    LaunchedEffect(canUnlockWithBiometric) {
        if (canUnlockWithBiometric && !isUnlocked) {
            triggerVaultBiometric()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = customTheme.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.2.dp, accentStart.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(if (isUnlocked) 0.84f else 0.72f)
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .testTag("private_vault_dialog")
        ) {
            if (!isUnlocked) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Brush.linearGradient(listOf(accentStart, accentEnd))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "الخزنة المخفية الآمنة",
                                color = customTheme.textPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("vault_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = customTheme.textSecondary)
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = when {
                                !hasPinConfigured && firstCreatedPin == null -> "أنشئ رمز قفل من 4 أرقام للخزنة"
                                !hasPinConfigured && firstCreatedPin != null -> "أعد إدخال الرمز للتأكيد"
                                else -> "أدخل رمز القفل لفتح الخزنة"
                            },
                            color = customTheme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        // Animated PIN Dots
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            repeat(4) { idx ->
                                val filled = idx < pinInput.length
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(if (filled) accentStart else Color.Transparent)
                                        .border(1.5.dp, if (filled) accentEnd else customTheme.border, CircleShape)
                                )
                            }
                        }

                        pinError?.let { err ->
                            Text(
                                text = err,
                                color = YouTubeRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("vault_pin_error")
                            )
                        }
                    }

                    // Tactile 48.dp+ Numeric Keypad
                    val handleDigit: (String) -> Unit = { digit ->
                        if (pinInput.length < 4) {
                            pinError = null
                            val next = pinInput + digit
                            pinInput = next
                            if (next.length == 4) {
                                if (!hasPinConfigured) {
                                    if (firstCreatedPin == null) {
                                        firstCreatedPin = next
                                        pinInput = ""
                                    } else if (firstCreatedPin == next) {
                                        if (onCreatePin(next)) {
                                            isUnlocked = true
                                        }
                                        pinInput = ""
                                    } else {
                                        pinError = "الرمزان غير متطابقين، أعد المحاولة"
                                        firstCreatedPin = null
                                        pinInput = ""
                                    }
                                } else {
                                    if (onVerifyPin(next)) {
                                        isUnlocked = true
                                        pinInput = ""
                                    } else {
                                        pinError = "رمز القفل غير صحيح"
                                        pinInput = ""
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val rows = listOf(
                            listOf("1", "2", "3"),
                            listOf("4", "5", "6"),
                            listOf("7", "8", "9"),
                            listOf("BIO", "0", "DEL")
                        )
                        rows.forEach { rowKeys ->
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                rowKeys.forEach { key ->
                                    when (key) {
                                        "BIO" -> {
                                            if (canUnlockWithBiometric) {
                                                Surface(
                                                    onClick = triggerVaultBiometric,
                                                    shape = CircleShape,
                                                    color = accentStart.copy(alpha = 0.18f),
                                                    border = BorderStroke(1.2.dp, accentStart.copy(alpha = 0.7f)),
                                                    modifier = Modifier
                                                        .size(60.dp)
                                                        .testTag("vault_key_biometric")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Default.Fingerprint,
                                                            contentDescription = "فتح الخزنة بالبصمة",
                                                            tint = accentStart,
                                                            modifier = Modifier.size(28.dp)
                                                        )
                                                    }
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.size(60.dp))
                                            }
                                        }
                                        "DEL" -> {
                                            Surface(
                                                onClick = { if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1) },
                                                shape = CircleShape,
                                                color = customTheme.surfaceVariant,
                                                modifier = Modifier
                                                    .size(60.dp)
                                                    .testTag("vault_key_del")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.Backspace,
                                                        contentDescription = "مسح",
                                                        tint = customTheme.textPrimary
                                                    )
                                                }
                                            }
                                        }
                                        else -> {
                                            Surface(
                                                onClick = { handleDigit(key) },
                                                shape = CircleShape,
                                                color = customTheme.surfaceVariant,
                                                border = BorderStroke(0.8.dp, customTheme.border),
                                                modifier = Modifier
                                                    .size(60.dp)
                                                    .testTag("vault_key_$key")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = key,
                                                        color = customTheme.textPrimary,
                                                        fontSize = 20.sp,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // UNLOCKED PRIVATE VAULT GALLERY
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .testTag("vault_unlocked_gallery"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Brush.linearGradient(listOf(accentStart, accentEnd))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.LockOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "الخزنة المخفية (${vaultItems.size})",
                                    color = customTheme.textPrimary,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "ملفاتك الخاصة مخفية عن المعرض والملفات",
                                    color = customTheme.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Row {
                            IconButton(
                                onClick = { isUnlocked = false },
                                modifier = Modifier.testTag("vault_lock_now_button")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = "قفل الخزنة", tint = accentStart)
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = customTheme.textSecondary)
                            }
                        }
                    }

                    HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)

                    if (isBiometricHardwareReady) {
                        Surface(
                            onClick = { onToggleBiometric(!biometricEnabled) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (biometricEnabled) accentStart.copy(alpha = 0.14f) else customTheme.surfaceVariant,
                            border = BorderStroke(
                                0.8.dp,
                                if (biometricEnabled) accentStart.copy(alpha = 0.55f) else customTheme.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("vault_toggle_biometric_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = null,
                                        tint = if (biometricEnabled) accentStart else customTheme.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "فتح الخزنة بالبصمة",
                                        color = customTheme.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = if (biometricEnabled) "مفعّل" else "متوقف",
                                    color = if (biometricEnabled) accentStart else customTheme.textSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    if (vaultItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = accentStart, modifier = Modifier.size(48.dp))
                                Text(
                                    text = "لا توجد ملفات مخفية حالياً",
                                    color = customTheme.textPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "اضغط على خيارات أي فيديو أو صوت ثم اختر «إخفاء في الخزنة»",
                                    color = customTheme.textSecondary,
                                    fontSize = 11.5.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(vaultItems, key = { it.id }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = customTheme.surfaceVariant,
                                    border = BorderStroke(0.7.dp, customTheme.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onPlayVaultItem(item) }
                                        .testTag("vault_item_${item.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(72.dp, 48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.Black),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            RealMediaThumbnail(
                                                uriString = "file://${item.vaultFilePath}",
                                                localFilePath = item.vaultFilePath,
                                                thumbnailLocalPath = item.thumbnailPath.takeIf { it.isNotBlank() },
                                                youtubeVideoId = item.youtubeVideoId,
                                                mediaType = item.mediaType,
                                                contentDescription = item.title,
                                                targetWidthDp = 140,
                                                targetHeightDp = 96,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Icon(
                                                Icons.Default.PlayArrow,
                                                contentDescription = "تشغيل",
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(10.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                color = customTheme.textPrimary,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = listOfNotNull(
                                                    item.channelName.takeIf { it.isNotBlank() },
                                                    item.durationFormatted.takeIf { it.isNotBlank() },
                                                    item.fileSizeFormatted.takeIf { it.isNotBlank() }
                                                ).joinToString(" • "),
                                                color = customTheme.textSecondary,
                                                fontSize = 10.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        IconButton(
                                            onClick = { onRestoreVaultItem(item) },
                                            modifier = Modifier.testTag("vault_restore_${item.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Visibility,
                                                contentDescription = "إظهار واستعادة",
                                                tint = Color(0xFF10B981)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteVaultItem(item) },
                                            modifier = Modifier.testTag("vault_delete_${item.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "حذف نهائي",
                                                tint = YouTubeRed
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("إغلاق الخزنة", color = customTheme.textPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
