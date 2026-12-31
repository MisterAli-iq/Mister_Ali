package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.util.Log
import androidx.activity.result.IntentSenderRequest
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
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.ui.theme.YouTubeBlack
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed
import com.example.ui.theme.YouTubeSurface
import com.example.ui.theme.YouTubeTextPrimary
import com.example.ui.theme.YouTubeTextSecondary
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onSkipSignIn: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Silent Auto-Sign-In on app startup if an authorized Google account exists
    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { /* Wait for user to tap interactive sign in */ },
            scope = coroutineScope
        )
    }

    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(YouTubeBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            // App Hero Icon
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .border(3.dp, YouTubeRed, CircleShape)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.mrtubi_app_icon_1795338076767),
                    contentDescription = "✪Mr. Tubi",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "✪Mr. Tubi",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = null,
                    tint = Color(0xFF64B5F6),
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = "منصة الفيديو والصوتيات والوسائط المحلية المتكاملة",
                color = YouTubeGold,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Cloud Features Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = YouTubeSurface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp)
                ) {
                    Text(
                        text = "تسجيل الدخول السحابي",
                        color = YouTubeTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    AuthFeatureItem(
                        icon = Icons.Default.CloudDone,
                        title = "مزامنة المفضلة عبر السحابة",
                        subtitle = "حفظ قائمة أغانيك المحبوبة في Firebase للوصول إليها من أي جهاز"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    AuthFeatureItem(
                        icon = Icons.Default.MusicNote,
                        title = "تشغيل وفيديوهات بدون انقطاع",
                        subtitle = "مشاهدة أحدث الفيديوهات والموسيقى وملفات الجهاز بجودة عالية"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    AuthFeatureItem(
                        icon = Icons.Default.Favorite,
                        title = "تخصيص ملفك الشخصي",
                        subtitle = "تسجيل دخول آمن وسريع عبر حسابك في Google"
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Error display if sign in fails
            errorMessage?.let { error ->
                Text(
                    text = error,
                    color = YouTubeRed,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Google Sign-In Interactive Button
            Button(
                onClick = {
                    isLoading = true
                    errorMessage = null
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { error ->
                            isLoading = false
                            errorMessage = error
                        },
                        scope = coroutineScope,
                        onAuthCancelled = {
                            isLoading = false
                        }
                    )
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.Black,
                        strokeWidth = 2.dp
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        // Google "G" colored text or icon
                        Text(
                            text = "G",
                            color = Color(0xFF4285F4),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "تسجيل الدخول باستخدام Google",
                            color = Color.Black,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Skip / Continue as Guest Button
            TextButton(
                onClick = onSkipSignIn,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("skip_sign_in_button")
            ) {
                Text(
                    text = "تخطي تسجيل الدخول والمتابعة كزائر ←",
                    color = YouTubeTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Developer Signature: ✪Mister Ali
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = YouTubeGold,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "حقوق التطوير محفوظة لـ ✪Mister Ali",
                    color = YouTubeGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun AuthFeatureItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(YouTubeRed.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = YouTubeRed,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                color = YouTubeTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = YouTubeTextSecondary,
                fontSize = 11.sp
            )
        }
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (e: Exception) {
        onUnauthenticated()
        return
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(context, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                Firebase.auth.signInWithCredential(authCredential).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: Exception) {
            onUnauthenticated()
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("تعذر العثور على شاشة نشطة لتسجيل الدخول")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (e: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val result = try {
                credentialManager.getCredential(activity, primaryRequest)
            } catch (primaryErr: Exception) {
                if (primaryErr is GetCredentialCancellationException) throw primaryErr
                // Fallback to GetGoogleIdOption(filterByAuthorizedAccounts = false) when Play Services bottom-sheet option is unavailable
                val fallbackGoogleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackGoogleIdOption)
                    .build()
                credentialManager.getCredential(activity, fallbackRequest)
            }
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                Firebase.auth.signInWithCredential(authCredential).await()
                onAuthSuccess()
            } else {
                onAuthError("نوع المصادقة غير متوقع")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "فشل تسجيل الدخول بواسطة Google")
        }
    }
}

fun signOutGoogleAccount(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignedOut: () -> Unit = {}
) {
    scope.launch {
        runCatching {
            Firebase.auth.signOut()
            credentialManager.clearCredentialState(androidx.credentials.ClearCredentialStateRequest())
        }
        onSignedOut()
    }
}

val YOUTUBE_OAUTH_SCOPES: List<Scope> = listOf(
    Scope("https://www.googleapis.com/auth/youtube.readonly"),
    Scope("https://www.googleapis.com/auth/youtube.force-ssl")
)

val YOUTUBE_READONLY_SCOPES: List<Scope> = listOf(
    Scope("https://www.googleapis.com/auth/youtube.readonly")
)

private fun mapYouTubeAuthExceptionToArabic(err: Throwable): String {
    val apiEx = err as? com.google.android.gms.common.api.ApiException
    return when (apiEx?.statusCode) {
        7 -> "تحقق من اتصال الإنترنت ثم أعد المحاولة"
        16, 12501 -> "تم إلغاء ربط حساب يوتيوب"
        10 -> "تعذر التحقق من صلاحيات Google على هذا الإصدار — تأكد من تحديث خدمات Google Play"
        28433, 28436 -> "تعذر إكمال تفويض يوتيوب حالياً، جرّب إعادة تسجيل الدخول بحساب Google"
        else -> err.localizedMessage?.takeIf { it.isNotBlank() && !it.startsWith("10:") }
            ?: "تعذر ربط حساب يوتيوب حالياً، يرجى المحاولة مرة أخرى"
    }
}

fun requestYouTubeOAuthAuthorization(
    context: Context,
    silentOnly: Boolean = false,
    accountEmail: String? = null,
    onAccessToken: (String) -> Unit,
    onResolutionNeeded: (IntentSenderRequest) -> Unit = {},
    onError: (String) -> Unit = {},
    onCancelled: () -> Unit = {}
) {
    val activity = context.findActivity()
    if (activity == null) {
        onError("تعذر فتح نافذة صلاحيات يوتيوب")
        return
    }
    val authClient = Identity.getAuthorizationClient(activity)
    val cleanEmail = accountEmail?.trim()?.takeIf { it.contains("@") }

    fun attemptAuthorize(scopes: List<Scope>, bindEmail: String?, allowFallbackToReadonly: Boolean) {
        val reqBuilder = AuthorizationRequest.builder()
            .setRequestedScopes(scopes)
        if (!bindEmail.isNullOrBlank()) {
            reqBuilder.setAccount(android.accounts.Account(bindEmail, "com.google"))
        }
        authClient
            .authorize(reqBuilder.build())
            .addOnSuccessListener { result ->
                val token = result.accessToken
                if (result.hasResolution()) {
                    val pendingIntent = result.pendingIntent
                    if (!silentOnly && pendingIntent != null) {
                        onResolutionNeeded(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
                    } else {
                        onError("مطلوب منح صلاحية الوصول إلى حساب يوتيوب")
                    }
                } else if (!token.isNullOrBlank()) {
                    onAccessToken(token)
                } else if (allowFallbackToReadonly) {
                    attemptAuthorize(YOUTUBE_READONLY_SCOPES, bindEmail = null, allowFallbackToReadonly = false)
                } else {
                    onError("لم يتم استلام رمز وصول يوتيوب")
                }
            }
            .addOnFailureListener { err ->
                Log.w("Auth", "YouTube authorization request failed (scopes=${scopes.size}, bound=${bindEmail != null}): ${err.message}")
                val apiEx = err as? com.google.android.gms.common.api.ApiException
                if (apiEx?.statusCode == 16 || apiEx?.statusCode == 12501) {
                    onCancelled()
                    return@addOnFailureListener
                }
                if (allowFallbackToReadonly) {
                    // Retry with minimal read-only YouTube scope without account restriction
                    attemptAuthorize(YOUTUBE_READONLY_SCOPES, bindEmail = null, allowFallbackToReadonly = false)
                } else {
                    onError(mapYouTubeAuthExceptionToArabic(err))
                }
            }
    }

    attemptAuthorize(
        scopes = YOUTUBE_OAUTH_SCOPES,
        bindEmail = cleanEmail,
        allowFallbackToReadonly = true
    )
}

fun handleYouTubeAuthorizationResult(
    context: Context,
    resultData: Intent?,
    onAccessToken: (String) -> Unit,
    onError: (String) -> Unit = {}
) {
    val activity = context.findActivity()
    val client = if (activity != null) {
        Identity.getAuthorizationClient(activity)
    } else {
        Identity.getAuthorizationClient(context)
    }
    runCatching {
        val authResult = client.getAuthorizationResultFromIntent(resultData)
        val token = authResult.accessToken
        if (!token.isNullOrBlank()) {
            onAccessToken(token)
        } else {
            onError("لم يتم منح صلاحية الوصول إلى يوتيوب")
        }
    }.onFailure { err ->
        Log.w("Auth", "YouTube authorization intent result failed: ${err.message}")
        onError(mapYouTubeAuthExceptionToArabic(err))
    }
}

