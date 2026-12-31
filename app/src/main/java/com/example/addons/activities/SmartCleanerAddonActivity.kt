package com.example.addons.activities

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.addons.AddonHostEvent
import com.example.addons.AddonIsolationRuntime
import com.example.ui.addons.SmartStorageCleanerDialog
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme

/**
 * Isolated standalone Activity for Smart Storage Cleaner (المنظّف الذكي للمساحة).
 * Scans duplicates, large files, and app cache cleanly outside MainActivity so the player never stutters.
 */
class SmartCleanerAddonActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialSnapshot = AddonIsolationRuntime.readHostSnapshot(applicationContext)

        setContent {
            RahmaRiadTheme(
                themeMode = initialSnapshot.themeMode,
                accentColor = initialSnapshot.accentColor,
                artistMode = initialSnapshot.artistMode
            ) {
                var downloads by remember { mutableStateOf(initialSnapshot.downloads) }
                var localFiles by remember { mutableStateOf(initialSnapshot.localFiles) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LocalCustomTheme.current.background)
                        .testTag("isolated_smart_cleaner_activity")
                ) {
                    SmartStorageCleanerDialog(
                        downloads = downloads,
                        localFiles = localFiles,
                        onDeleteCandidates = { candidates ->
                            val deletedIds = candidates.map { it.id }.toSet()
                            downloads = downloads.filterNot { it.id in deletedIds }
                            localFiles = localFiles.filterNot { it.id in deletedIds }
                            AddonIsolationRuntime.emitEvent(
                                event = AddonHostEvent.DeleteCleanerCandidates(candidates),
                                context = this@SmartCleanerAddonActivity
                            )
                            Toast.makeText(
                                this@SmartCleanerAddonActivity,
                                "تم حذف ${candidates.size} ملف وتوفير المساحة بنجاح",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onCacheClearedMessage = { message ->
                            Toast.makeText(this@SmartCleanerAddonActivity, message, Toast.LENGTH_SHORT).show()
                            AddonIsolationRuntime.emitEvent(
                                event = AddonHostEvent.ShowMessage(message),
                                context = this@SmartCleanerAddonActivity
                            )
                        },
                        onDismiss = { finish() }
                    )
                }
            }
        }
    }
}
