package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.security.BiometricAuthHelper
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeRed

/**
 * Full-screen luxury App Lock overlay with 4-digit PIN keypad and one-tap Biometric
 * (Fingerprint / Face) unlock. Automatically prompts biometric authentication on appear
 * when enabled and available on device.
 */
@Composable
fun AppLockOverlay(
    biometricEnabled: Boolean,
    onVerifyPin: (String) -> Boolean,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    val accent = customTheme.artistAccent
    val canUseBiometric = remember(context, biometricEnabled) {
        biometricEnabled && BiometricAuthHelper.isBiometricAvailable(context)
    }

    var pinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val triggerBiometric: () -> Unit = {
        errorMessage = null
        BiometricAuthHelper.authenticate(
            context = context,
            title = "فتح التطبيق بالبصمة",
            subtitle = "ضع إصبعك على المستشعر لفتح التطبيق فوراً",
            negativeButtonText = "استخدام الرمز السري",
            onSuccess = { onUnlocked() },
            onError = { msg -> errorMessage = msg }
        )
    }

    LaunchedEffect(canUseBiometric) {
        if (canUseBiometric) {
            triggerBiometric()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        customTheme.background,
                        customTheme.surface,
                        customTheme.background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("app_lock_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(accent, Color(0xFF2563EB))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
                Text(
                    text = "التطبيق محمي بالقفل",
                    color = customTheme.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (canUseBiometric) {
                        "استخدم بصمة الإصبع أو أدخل الرمز السري"
                    } else {
                        "أدخل الرمز السري المكوّن من 4 أرقام للمتابعة"
                    },
                    color = customTheme.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )

                // PIN Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)
                ) {
                    repeat(4) { idx ->
                        val filled = idx < pinInput.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (filled) accent else Color.Transparent)
                                .border(1.8.dp, if (filled) accent else customTheme.border, CircleShape)
                        )
                    }
                }

                errorMessage?.let { err ->
                    Text(
                        text = err,
                        color = YouTubeRed,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("app_lock_error_text")
                    )
                }
            }

            val handleDigit: (String) -> Unit = { digit ->
                if (pinInput.length < 4) {
                    errorMessage = null
                    val next = pinInput + digit
                    pinInput = next
                    if (next.length == 4) {
                        if (onVerifyPin(next)) {
                            pinInput = ""
                            onUnlocked()
                        } else {
                            errorMessage = "الرمز السري غير صحيح"
                            pinInput = ""
                        }
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BIO", "0", "DEL")
                )
                rows.forEach { rowKeys ->
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        rowKeys.forEach { key ->
                            when (key) {
                                "BIO" -> {
                                    if (canUseBiometric) {
                                        Surface(
                                            onClick = triggerBiometric,
                                            shape = CircleShape,
                                            color = accent.copy(alpha = 0.16f),
                                            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f)),
                                            modifier = Modifier
                                                .size(66.dp)
                                                .testTag("app_lock_biometric_key")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Fingerprint,
                                                    contentDescription = "فتح بالبصمة",
                                                    tint = accent,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.size(66.dp))
                                    }
                                }
                                "DEL" -> {
                                    Surface(
                                        onClick = { if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1) },
                                        shape = CircleShape,
                                        color = customTheme.surfaceVariant,
                                        modifier = Modifier
                                            .size(66.dp)
                                            .testTag("app_lock_key_del")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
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
                                        border = BorderStroke(0.9.dp, customTheme.border),
                                        modifier = Modifier
                                            .size(66.dp)
                                            .testTag("app_lock_key_$key")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = key,
                                                color = customTheme.textPrimary,
                                                fontSize = 22.sp,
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

            if (canUseBiometric) {
                FilledTonalButton(
                    onClick = triggerBiometric,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = accent.copy(alpha = 0.16f),
                        contentColor = accent
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("app_lock_biometric_button")
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("فتح سريع بالبصمة", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

/**
 * Dialog used from Settings to create a new 4-digit PIN when enabling App Lock.
 */
@Composable
fun AppLockPinSetupDialog(
    onPinConfirmed: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accent = customTheme.artistAccent
    var pinInput by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = customTheme.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("app_lock_pin_setup_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "إعداد قفل التطبيق",
                            color = customTheme.textPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = customTheme.textSecondary)
                    }
                }

                Text(
                    text = if (firstPin == null) {
                        "اختر رمز قفل من 4 أرقام لحماية التطبيق"
                    } else {
                        "أعد إدخال الرمز لتأكيده"
                    },
                    color = customTheme.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < pinInput.length
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(if (filled) accent else Color.Transparent)
                                .border(1.5.dp, if (filled) accent else customTheme.border, CircleShape)
                        )
                    }
                }

                errorMsg?.let {
                    Text(
                        text = it,
                        color = YouTubeRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                val handleDigit: (String) -> Unit = { digit ->
                    if (pinInput.length < 4) {
                        errorMsg = null
                        val next = pinInput + digit
                        pinInput = next
                        if (next.length == 4) {
                            if (firstPin == null) {
                                firstPin = next
                                pinInput = ""
                            } else if (firstPin == next) {
                                onPinConfirmed(next)
                            } else {
                                errorMsg = "الرمزان غير متطابقين، حاول مجدداً"
                                firstPin = null
                                pinInput = ""
                            }
                        }
                    }
                }

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            row.forEach { key ->
                                when (key) {
                                    "" -> Spacer(modifier = Modifier.size(56.dp))
                                    "DEL" -> {
                                        Surface(
                                            onClick = { if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1) },
                                            shape = CircleShape,
                                            color = customTheme.surfaceVariant,
                                            modifier = Modifier.size(56.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "مسح", tint = customTheme.textPrimary)
                                            }
                                        }
                                    }
                                    else -> {
                                        Surface(
                                            onClick = { handleDigit(key) },
                                            shape = CircleShape,
                                            color = customTheme.surfaceVariant,
                                            border = BorderStroke(0.8.dp, customTheme.border),
                                            modifier = Modifier.size(56.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(key, color = customTheme.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
