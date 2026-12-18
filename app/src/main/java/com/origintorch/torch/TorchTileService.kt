package com.origintorch.torch

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class TorchTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()

        val nextState = !TorchController.isOn
        TorchController.setTorch(this, nextState, TorchController.brightness)
        syncTileState()
    }

    fun openTopCard() {
        val intent = Intent(this, TorchCardActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        startActivity(intent)
    }

    private fun syncTileState() {
        qsTile?.apply {
            state = if (TorchController.isOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.app_name)
            updateTile()
        }
    }
}
