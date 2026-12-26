package com.motoveyn.app.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.motoveyn.app.ble.BleLinkState
import com.motoveyn.app.ble.MotoveynBleManager
import com.motoveyn.app.data.MotoveynRepository

/**
 * Android Quick Settings shade tile for 1-tap NS200 BLE Auto-Connect / Disconnect.
 */
class MotoveynQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val ble = MotoveynBleManager.getInstance(applicationContext)
        val repo = MotoveynRepository(applicationContext)
        val settings = repo.loadSettings()

        if (ble.linkState.value == BleLinkState.CONNECTED || ble.linkState.value == BleLinkState.CONNECTING) {
            ble.disconnect()
        } else if (ble.isUserDisconnected && settings.autoConnectOnIgnition) {
            ble.autoConnectEnabled = true
            ble.startAutoConnectLoop()
        } else {
            val next = !settings.autoConnectOnIgnition
            repo.saveSettings(settings.copy(autoConnectOnIgnition = next))
            ble.autoConnectEnabled = next
            if (next) ble.startAutoConnectLoop() else ble.stopAutoConnectLoop()
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val ble = MotoveynBleManager.getInstance(applicationContext)
        val settings = MotoveynRepository(applicationContext).loadSettings()
        val state = ble.linkState.value

        tile.label = "NS200 BLE"
        when (state) {
            BleLinkState.CONNECTED -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = ble.connectedDeviceName.value.ifBlank { "Connected" }
                }
            }
            BleLinkState.SCANNING, BleLinkState.CONNECTING -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = if (state == BleLinkState.CONNECTING) "Connecting..." else "Auto-Scan"
                }
            }
            BleLinkState.DISCONNECTED -> {
                val autoActive = settings.autoConnectOnIgnition && !ble.isUserDisconnected
                tile.state = if (autoActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = when {
                        ble.isUserDisconnected -> "Disconnected"
                        settings.autoConnectOnIgnition -> "Auto-Connect ON"
                        else -> "Paused"
                    }
                }
            }
        }
        tile.updateTile()
    }
}
