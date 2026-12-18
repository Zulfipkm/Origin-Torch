package com.origintorch.torch

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build

object TorchController {
    var isOn: Boolean = false
        private set
    var brightness: Float = 0.7f
        private set
    var spread: Float = 0.5f
        private set

    fun setTorch(context: Context, enable: Boolean, level: Float = brightness) {
        brightness = level.coerceIn(0.05f, 1f)
        isOn = enable
        applyCameraTorch(context)
    }

    fun setBrightness(context: Context, value: Float) {
        brightness = value.coerceIn(0.05f, 1f)
        if (isOn) {
            applyCameraTorch(context)
        }
    }

    fun setSpread(context: Context, value: Float) {
        spread = value.coerceIn(0f, 1f)
        if (isOn) {
            applyCameraTorch(context)
        }
    }

    private fun applyCameraTorch(context: Context) {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val cameraId = manager.cameraIdList.firstOrNull { id ->
            val chars = manager.getCameraCharacteristics(id)
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            facing == CameraCharacteristics.LENS_FACING_BACK && hasFlash
        } ?: return

        try {
            if (!isOn) {
                manager.setTorchMode(cameraId, false)
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val chars = manager.getCameraCharacteristics(cameraId)
                val maxStrength = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                if (maxStrength > 1) {
                    val level = (brightness * maxStrength).toInt().coerceIn(1, maxStrength)
                    manager.turnOnTorchWithStrengthLevel(cameraId, level)
                    return
                }
            }
            manager.setTorchMode(cameraId, true)
        } catch (_: Exception) {
            // Ignore hardware/permission errors on unsupported devices
        }
    }
}
