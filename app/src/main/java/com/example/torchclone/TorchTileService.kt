package com.example.torchclone

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class TorchTileService : TileService() {

    private var isTorchOn = false
    private var backCameraId: String? = null

    override fun onStartListening() {
        super.onStartListening()
        val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        backCameraId = cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
        qsTile?.state = if (isTorchOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        qsTile?.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val camId = backCameraId ?: return
        isTorchOn = !isTorchOn
        runCatching { cm.setTorchMode(camId, isTorchOn) }
        qsTile?.state = if (isTorchOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        qsTile?.updateTile()
    }
}
