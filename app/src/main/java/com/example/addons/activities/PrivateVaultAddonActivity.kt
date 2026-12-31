package com.example.addons.activities

import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.addons.AddonHostEvent
import com.example.addons.AddonIsolationRuntime
import com.example.addons.AddonManager
import com.example.addons.AppAddonId
import com.example.ui.addons.PrivateVaultDialog
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Isolated standalone Activity for the Private Media Vault (الخزنة المخفية الآمنة).
 * Sets FLAG_SECURE to prevent screenshots & recents thumbnails, owns its own AddonManager,
 * and runs all vault file operations on its dedicated low-priority thread pool.
 */
class PrivateVaultAddonActivity : ComponentActivity() {

    private val addonManager by lazy { AddonManager(applicationContext) }
    private val isolatedDispatcher by lazy { AddonIsolationRuntime.dispatcherFor(AppAddonId.PRIVATE_VAULT) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        enableEdgeToEdge()

        val snapshot = AddonIsolationRuntime.readHostSnapshot(applicationContext)

        setContent {
            RahmaRiadTheme(
                themeMode = snapshot.themeMode,
                accentColor = snapshot.accentColor,
                artistMode = snapshot.artistMode
            ) {
                val hasPin by addonManager.hasVaultPinFlow.collectAsState()
                val vaultItems by addonManager.vaultItems.collectAsState()
                val biometricEnabled by addonManager.vaultBiometricEnabled.collectAsState()
                val scope = rememberCoroutineScope()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LocalCustomTheme.current.background)
                        .testTag("isolated_private_vault_activity")
                ) {
                    PrivateVaultDialog(
                        hasPinConfigured = hasPin,
                        vaultItems = vaultItems,
                        biometricEnabled = biometricEnabled,
                        onToggleBiometric = addonManager::setVaultBiometricEnabled,
                        onVerifyPin = addonManager::verifyVaultPin,
                        onCreatePin = addonManager::setVaultPin,
                        onPlayVaultItem = { item ->
                            AddonIsolationRuntime.emitEvent(
                                event = AddonHostEvent.PlayVaultItem(item),
                                context = this@PrivateVaultAddonActivity
                            )
                            finish()
                        },
                        onRestoreVaultItem = { item ->
                            scope.launch {
                                val res = withContext(isolatedDispatcher) {
                                    addonManager.restoreFromVault(item)
                                }
                                res.onSuccess { restoredFile ->
                                    AddonIsolationRuntime.emitEvent(
                                        event = AddonHostEvent.VaultItemRestored(item, restoredFile),
                                        context = this@PrivateVaultAddonActivity
                                    )
                                    Toast.makeText(
                                        this@PrivateVaultAddonActivity,
                                        "تمت استعادة «${item.title}» إلى التنزيلات",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    Toast.makeText(
                                        this@PrivateVaultAddonActivity,
                                        err.localizedMessage ?: "تعذر استعادة الملف",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        onDeleteVaultItem = { item ->
                            scope.launch {
                                withContext(isolatedDispatcher) {
                                    addonManager.deleteFromVault(item)
                                }
                                AddonIsolationRuntime.emitEvent(
                                    event = AddonHostEvent.VaultStateChanged,
                                    context = this@PrivateVaultAddonActivity
                                )
                                Toast.makeText(
                                    this@PrivateVaultAddonActivity,
                                    "تم حذف الملف نهائياً من الخزنة",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onDismiss = { finish() }
                    )
                }
            }
        }
    }
}
