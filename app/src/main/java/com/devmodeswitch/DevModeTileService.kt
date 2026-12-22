package com.devmodeswitch

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast

class DevModeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        when (val result = DevModeManager.toggle(this)) {
            is ToggleResult.Success -> refreshTile()
            is ToggleResult.Failure -> {
                refreshTile()
                Toast.makeText(this, result.reason, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        when (DevModeManager.readState(this)) {
            DevModeState.On -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = getString(R.string.tile_label)
                setSubtitle(tile, getString(R.string.status_on))
                tile.icon = Icon.createWithResource(this, R.drawable.ic_dev_on)
            }
            DevModeState.Off -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = getString(R.string.tile_label)
                setSubtitle(tile, getString(R.string.status_off))
                tile.icon = Icon.createWithResource(this, R.drawable.ic_dev_off)
            }
            DevModeState.MissingPermission -> {
                tile.state = Tile.STATE_UNAVAILABLE
                tile.label = getString(R.string.tile_label)
                setSubtitle(tile, getString(R.string.status_no_perm))
                tile.icon = Icon.createWithResource(this, R.drawable.ic_dev_locked)
            }
        }
        tile.updateTile()
    }

    private fun setSubtitle(tile: Tile, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = text
        }
    }
}
