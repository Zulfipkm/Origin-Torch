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

    fun syncExternalState(context: Context, enabled: Boolean) {
        isOn = enabled
        if (!enabled) {
            TorchIslandService.syncState(context, false, brightness)
            FloatingTorchOverlay.hide()
        } else {
            FloatingTorchOverlay.syncCardState()
        }
    }

    fun setTorch(context: Context, enable: Boolean, level: Float = brightness) {
        brightness = level.coerceIn(0.05f, 1f)
        isOn = enable
        applyCameraTorch(context)
        TorchIslandService.syncState(context, isOn, brightness)
        if (isOn) {
            FloatingTorchOverlay.syncCardState()
        } else {
            FloatingTorchOverlay.hide()
        }
    }

    fun setBrightness(context: Context, value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        if (clamped <= 0.02f) {
            brightness = 0.05f
            if (isOn) {
                setTorch(context, false, brightness)
            }
            return
        }

        brightness = clamped.coerceIn(0.05f, 1f)
        isOn = true
        applyCameraTorch(context)
        TorchIslandService.syncState(context, true, brightness)
        FloatingTorchOverlay.syncCardState()
    }

    fun setSpread(context: Context, value: Float) {
        spread = value.coerceIn(0f, 1f)
        if (isOn) {
            applyCameraTorch(context)
            FloatingTorchOverlay.syncCardState()
        }
    }

    private fun applyCameraTorch(context: Context) {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val cameraId = findBackFlashCameraId(manager) ?: return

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
        }
    }

    fun findBackFlashCameraId(manager: CameraManager): String? {
        return try {
            manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK &&
                    chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }
}
