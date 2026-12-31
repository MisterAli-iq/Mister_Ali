package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.model.AppSettings
import com.example.model.ArtistMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AboutScreen(
    currentUser: FirebaseUser? = null,
    settings: AppSettings = AppSettings(),
    onToggleRahmaRiadMode: ((Boolean) -> Unit)? = null,
    onToggleBasimKarbalaiMode: ((Boolean) -> Unit)? = null,
    onSelectGeneralMode: (() -> Unit)? = null,
    onUpdateSettings: ((AppSettings) -> Unit)? = null,
    onSignOut: () -> Unit = {},
    onPromptSignIn: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onBack: () -> Unit = onNavigateToSettings,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val scrollState = rememberScrollState()
    val accentHex = Color(settings.accentColor.hex)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(customTheme.background)
            .verticalScroll(
                state = scrollState,
                flingBehavior = com.example.ui.components.rememberSmoothFlingBehavior()
            )
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("about_screen")
    ) {
        // Top Back Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("about_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "رجوع",
                    tint = customTheme.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "حول التطبيق والمطور",
                color = customTheme.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Hero Artist Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = customTheme.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF0D47A1), SkyBlue, Color(0xFF0E1B2A))
                            )
                        )
                )

                // Avatar floating on the seam
                Box(
                    modifier = Modifier
                        .padding(top = 0.dp)
                        .size(86.dp)
                        .clip(CircleShape)
                        .border(3.dp, SkyBlue, CircleShape)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.mrtubi_app_icon_1795338076767),
                        contentDescription = "✪Mr. Tubi",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "✪Mr. Tubi",
                        color = customTheme.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = "موثق",
                        tint = SkyBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = "تطبيق وسائط متكامل لجميع المواضيع والمجالات",
                    color = if (customTheme.isDark) SkyBlueLight else SkyBlue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "مشغل فيديو وصوت متكامل يدعم تصفح المجلدات المحلية بسهولة والبحث وتشغيل المحتوى من يوتيوب وتصفح الشورتز والريلز.",
                    color = customTheme.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Luxury Developer Rights Card: ✪Mister Ali
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF2E0509),
                            Color(0xFF1E1500),
                            Color(0xFF1A1A1A)
                        )
                    )
                )
                .border(1.5.dp, YouTubeGold, RoundedCornerShape(16.dp))
                .padding(18.dp)
                .testTag("developer_rights_card")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = YouTubeGold,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "✪Mister Ali",
                        color = YouTubeGold,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = YouTubeGold,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "تطوير وبرمجة وتصميم التطبيق بالكامل",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "جميع الحقوق محفوظة للمطور ✪Mister Ali © 2026",
                    color = Color(0xFFD0D7E2),
                    fontSize = 11.sp
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = YouTubeGold.copy(alpha = 0.3f), thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("النسخة", color = Color(0xFFD0D7E2), fontSize = 11.sp)
                        Text("v1.0 Pro", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("الواجهة", color = Color(0xFFD0D7E2), fontSize = 11.sp)
                        Text(
                            if (customTheme.isDark) "الوضع الداكن" else "الوضع الفاتح",
                            color = SkyBlueLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("الوضع", color = Color(0xFFD0D7E2), fontSize = 11.sp)
                        Text("أوفلاين & أونلاين", color = Color(0xFF4CAF50), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Artist & General Mode Switch Cards ("رحمة رياض" • "باسم الكربلائي" • "الوضع العام")
        Card(
            colors = CardDefaults.cardColors(containerColor = customTheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (settings.rahmaRiadModeEnabled) YouTubeGold.copy(alpha = 0.65f) else customTheme.border
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rahma_riad_mode_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(YouTubeGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = YouTubeGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "رحمة رياض",
                            color = customTheme.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (settings.rahmaRiadModeEnabled) {
                                "مفعّل: واجهة رحمة رياض وأولوية أعمالها • يعاد تشغيل التطبيق عند التبديل"
                            } else {
                                "معطّل: تفعيله يعيد تشغيل التطبيق بواجهة رحمة رياض"
                            },
                            color = customTheme.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Switch(
                    checked = settings.rahmaRiadModeEnabled,
                    onCheckedChange = { enabled ->
                        if (onToggleRahmaRiadMode != null) {
                            onToggleRahmaRiadMode(enabled)
                        } else {
                            onUpdateSettings?.invoke(
                                settings.copy(
                                    rahmaRiadModeEnabled = enabled,
                                    basimKarbalaiModeEnabled = if (enabled) false else settings.basimKarbalaiModeEnabled
                                )
                            )
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = YouTubeGold
                    ),
                    modifier = Modifier.testTag("toggle_rahma_riad_mode")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = customTheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (settings.basimKarbalaiModeEnabled) Color(0xFF00897B).copy(alpha = 0.75f) else customTheme.border
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("basim_karbalai_mode_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF00897B).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = Color(0xFF00897B),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "باسم الكربلائي",
                            color = customTheme.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (settings.basimKarbalaiModeEnabled) {
                                "مفعّل: لطميات، قصائد، مجالس، أدعية، أناشيد، رواديد فقط • يعاد تشغيل التطبيق عند التبديل"
                            } else {
                                "معطّل: تفعيله يعيد تشغيل التطبيق بوضع باسم بدون أغاني أبداً"
                            },
                            color = customTheme.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Switch(
                    checked = settings.basimKarbalaiModeEnabled,
                    onCheckedChange = { enabled ->
                        if (onToggleBasimKarbalaiMode != null) {
                            onToggleBasimKarbalaiMode(enabled)
                        } else {
                            onUpdateSettings?.invoke(
                                settings.copy(
                                    basimKarbalaiModeEnabled = enabled,
                                    rahmaRiadModeEnabled = if (enabled) false else settings.rahmaRiadModeEnabled
                                )
                            )
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF00897B)
                    ),
                    modifier = Modifier.testTag("toggle_basim_karbalai_mode")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val isGeneralMode = settings.activeArtistMode == ArtistMode.NEUTRAL
        Card(
            colors = CardDefaults.cardColors(containerColor = customTheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (isGeneralMode) accentHex.copy(alpha = 0.75f) else customTheme.border
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("general_mode_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentHex.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = accentHex,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "الوضع العام",
                            color = customTheme.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isGeneralMode) {
                                "مفعّل الآن: جميع المواضيع والمحتويات المتنوعة"
                            } else {
                                "التبديل للوضع العام يعيد تشغيل التطبيق بواجهة شاملة ومتنوعة"
                            },
                            color = customTheme.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        if (!isGeneralMode) {
                            if (onSelectGeneralMode != null) {
                                onSelectGeneralMode()
                            } else {
                                onUpdateSettings?.invoke(
                                    settings.copy(
                                        rahmaRiadModeEnabled = false,
                                        basimKarbalaiModeEnabled = false
                                    )
                                )
                            }
                        }
                    },
                    enabled = !isGeneralMode,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isGeneralMode) accentHex.copy(alpha = 0.4f) else accentHex
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("switch_to_general_mode_button")
                ) {
                    Text(
                        text = if (isGeneralMode) "مفعّل" else "تشغيل",
                        color = accentHex,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (currentUser != null) {
            // User Profile & Cloud Sync Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_account_card"),
                colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(SkyBlue.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "حساب المستخدم",
                                tint = SkyBlue,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentUser.displayName ?: "مستخدم ✪Mr. Tubi",
                                color = customTheme.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = currentUser.email ?: "حساب Google متصل",
                                color = customTheme.textSecondary,
                                fontSize = 12.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1B5E20))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CloudDone,
                                    contentDescription = null,
                                    tint = Color(0xFF81C784),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "سحابي",
                                    color = Color(0xFFE8F5E9),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedButton(
                        onClick = {
                            signOutUser(credentialManager, coroutineScope) {
                                onSignOut()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = YouTubeRed
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, YouTubeRed.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.ExitToApp,
                            contentDescription = null,
                            tint = YouTubeRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "تسجيل الخروج من الحساب",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            // Guest Mode Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guest_account_card"),
                colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(customTheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = customTheme.textSecondary,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "وضع الزائر (غير مسجل)",
                                color = customTheme.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "سجّل الدخول بحساب Google لحفظ مفضلتك سحابياً",
                                color = customTheme.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = onPromptSignIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_in_from_about_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SkyBlue,
                            contentColor = Color.White
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "G",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تسجيل الدخول بحساب Google",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Features Checklist
        Text(
            text = "مميزات تطبيق ✪Mr. Tubi",
            color = customTheme.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = customTheme.surface),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                FeatureRow(
                    icon = Icons.Default.PlayCircle,
                    title = "مشغل فيديو وصوت بأسلوب يوتيوب",
                    subtitle = "تحكم كامل بتقديم 10 ثوان، تسريع الصوت، وتكرار التشغيل"
                )
                Spacer(modifier = Modifier.height(10.dp))
                FeatureRow(
                    icon = Icons.Default.Download,
                    title = "تنزيل كامل للاستماع أوفلاين",
                    subtitle = "إمكانية تحميل الفيديو كاملاً (MP4) أو الصوت فقط (MP3)"
                )
                Spacer(modifier = Modifier.height(10.dp))
                FeatureRow(
                    icon = Icons.Default.Favorite,
                    title = "قائمة المفضلة الخاصة",
                    subtitle = "حفظ أغانيك المحبوبة للوصول السريع إليها بنقرة واحدة"
                )
                Spacer(modifier = Modifier.height(10.dp))
                FeatureRow(
                    icon = Icons.Default.Share,
                    title = "مشاركة سهلة واستقبال روابط يوتيوب",
                    subtitle = "مشاركة البطاقات وتشغيل أو تنزيل الروابط المشاركة مباشرة"
                )
                Spacer(modifier = Modifier.height(10.dp))
                FeatureRow(
                    icon = Icons.Default.NotificationsActive,
                    title = "تنبيهات عند صدور أي جديد",
                    subtitle = "إشعارات فورية بكل كليب وحفل وأغنية جديدة فور إطلاقها"
                )
            }
        }

        Spacer(modifier = Modifier.height(90.dp))
    }
}

@Composable
private fun FeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    val customTheme = LocalCustomTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(SkyBlue.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SkyBlue,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column {
            Text(
                text = title,
                color = customTheme.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = customTheme.textSecondary,
                fontSize = 11.sp
            )
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

