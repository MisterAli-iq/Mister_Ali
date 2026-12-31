package com.example.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.SettingsManager

/**
 * Handles interactive controls directly from the System-Wide Volume Boost notification:
 * - Increase (+10%)
 * - Decrease (-10%)
 * - Reset to default (0% boost, 0% frequency)
 * - Stop (disables volume boost & dismisses the notification)
 */
class VolumeBoostControlReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_INCREASE_BOOST = "com.example.action.VOLUME_BOOST_INCREASE"
        const val ACTION_DECREASE_BOOST = "com.example.action.VOLUME_BOOST_DECREASE"
        const val ACTION_RESET_BOOST = "com.example.action.VOLUME_BOOST_RESET"
        const val ACTION_STOP_BOOST = "com.example.action.VOLUME_BOOST_STOP"
        private const val BOOST_STEP = 10
    }

    override fun onReceive(context: Context, intent: Intent?) {
        runCatching {
            val action = intent?.action ?: return
            val appCtx = context.applicationContext ?: context
            val settingsManager = SettingsManager(appCtx)
            val current = VolumeBoostManager.state.value

            val updated = when (action) {
                ACTION_INCREASE_BOOST -> current.copy(
                    enabled = true,
                    boostPercent = (current.boostPercent + BOOST_STEP).coerceIn(0, 100)
                )
                ACTION_DECREASE_BOOST -> current.copy(
                    enabled = true,
                    boostPercent = (current.boostPercent - BOOST_STEP).coerceIn(0, 100)
                )
                ACTION_RESET_BOOST -> current.copy(
                    enabled = true,
                    boostPercent = 0,
                    frequencyPercent = 0
                )
                ACTION_STOP_BOOST -> current.copy(
                    enabled = false
                )
                else -> return
            }

            settingsManager.updateVolumeBoostSettings(
                enabled = updated.enabled,
                boostPercent = updated.boostPercent,
                frequencyPercent = updated.frequencyPercent,
                scope = updated.scope
            )
            VolumeBoostManager.applyState(appCtx, updated)
        }
    }
}
