package com.origintorch.torch

import android.app.Application
import android.content.Context
import android.hardware.camera2.CameraManager

class TorchApp : Application() {

    private var cameraManager: CameraManager? = null
    private var torchCameraId: String? = null

    private val globalTorchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                TorchController.syncExternalState(this@TorchApp, enabled)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        TorchIslandService.ensureChannel(this)

        val manager = getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        cameraManager = manager
        torchCameraId = TorchController.findBackFlashCameraId(manager)
        try {
            manager.registerTorchCallback(globalTorchCallback, null)
        } catch (_: Exception) {
        }
    }
}
