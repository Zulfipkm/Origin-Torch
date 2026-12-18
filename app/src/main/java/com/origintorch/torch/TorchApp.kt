package com.origintorch.torch

import android.app.Application
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager

class TorchApp : Application() {

    private var cameraManager: CameraManager? = null
    private var torchCameraId: String? = null

    private val globalTorchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                TorchController.syncExternalState(enabled)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        TorchIslandService.ensureChannel(this)

        val manager = getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        cameraManager = manager
        torchCameraId = manager.cameraIdList.firstOrNull { id ->
            val chars = manager.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK &&
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        try {
            manager.registerTorchCallback(globalTorchCallback, null)
        } catch (_: Exception) {
        }
    }
}
