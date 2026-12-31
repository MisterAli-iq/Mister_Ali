package com.example.addons.activities

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.addons.AddonHostEvent
import com.example.addons.AddonIsolationRuntime
import com.example.ui.components.AudioEqualizerSheet
import com.example.ui.theme.RahmaRiadTheme

/**
 * Isolated translucent floating Activity for the 5-band Audio Equalizer (المعادل الصوتي الاحترافي).
 * Adjusting frequencies & Bass Boost happens inside this independent Compose root and dispatches
 * live DSP updates without triggering any recomposition in MainActivity or stuttering video frames.
 */
class AudioEqualizerAddonActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val snapshot = AddonIsolationRuntime.readHostSnapshot(applicationContext)

        setContent {
            RahmaRiadTheme(
                themeMode = snapshot.themeMode,
                accentColor = snapshot.accentColor,
                artistMode = snapshot.artistMode
            ) {
                var enabled by remember { mutableStateOf(snapshot.equalizerEnabled) }
                var preset by remember { mutableStateOf(snapshot.equalizerPreset) }
                var bands by remember { mutableStateOf(snapshot.equalizerBandLevelsMb) }
                var bassBoost by remember { mutableIntStateOf(snapshot.bassBoostPercent) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("isolated_audio_equalizer_activity")
                ) {
                    AudioEqualizerSheet(
                        enabled = enabled,
                        selectedPreset = preset,
                        bandLevelsMb = bands,
                        bassBoostPercent = bassBoost,
                        onUpdateEqualizer = { nextEnabled, nextPreset, nextBands, nextBass ->
                            enabled = nextEnabled
                            preset = nextPreset
                            bands = nextBands
                            bassBoost = nextBass
                            AddonIsolationRuntime.emitEvent(
                                event = AddonHostEvent.UpdateEqualizer(
                                    enabled = nextEnabled,
                                    preset = nextPreset,
                                    bandLevelsMb = nextBands,
                                    bassBoostPercent = nextBass
                                ),
                                context = this@AudioEqualizerAddonActivity
                            )
                        },
                        onDismiss = { finish() }
                    )
                }
            }
        }
    }
}
