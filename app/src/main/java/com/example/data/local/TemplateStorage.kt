package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.model.ButtonTemplateInfo
import com.example.data.model.ButtonTemplateKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.FileOutputStream

class TemplateStorage(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("rok_button_templates", Context.MODE_PRIVATE)
    private val templatesDir = File(appContext.filesDir, "button_templates").apply { mkdirs() }

    private val _templatesFlow = MutableStateFlow(loadAll())
    val templatesFlow: StateFlow<Map<ButtonTemplateKey, ButtonTemplateInfo>> = _templatesFlow.asStateFlow()

    private fun templateFile(key: ButtonTemplateKey): File = File(templatesDir, "${key.name}.png")

    private fun loadAll(): Map<ButtonTemplateKey, ButtonTemplateInfo> {
        return ButtonTemplateKey.entries.associateWith { key ->
            val file = templateFile(key)
            val exists = file.exists() && file.length() > 0L
            ButtonTemplateInfo(
                key = key,
                isCaptured = exists,
                imagePath = if (exists) file.absolutePath else null,
                anchorXRatio = prefs.getFloat("${key.name}_ax", key.defaultAnchorX),
                anchorYRatio = prefs.getFloat("${key.name}_ay", key.defaultAnchorY),
                widthRatio = prefs.getFloat("${key.name}_wr", 0.09f),
                heightRatio = prefs.getFloat("${key.name}_hr", 0.11f),
                sourceFrameWidth = prefs.getInt("${key.name}_fw", 960),
                sourceFrameHeight = prefs.getInt("${key.name}_fh", 540),
                capturedAt = prefs.getLong("${key.name}_at", 0L)
            )
        }
    }

    fun saveTemplate(
        key: ButtonTemplateKey,
        croppedBitmap: Bitmap,
        anchorXRatio: Float,
        anchorYRatio: Float,
        widthRatio: Float,
        heightRatio: Float,
        sourceFrameWidth: Int,
        sourceFrameHeight: Int
    ): ButtonTemplateInfo {
        val outFile = templateFile(key)
        FileOutputStream(outFile).use { fos ->
            croppedBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        val now = System.currentTimeMillis()
        prefs.edit()
            .putFloat("${key.name}_ax", anchorXRatio.coerceIn(0.02f, 0.98f))
            .putFloat("${key.name}_ay", anchorYRatio.coerceIn(0.02f, 0.98f))
            .putFloat("${key.name}_wr", widthRatio.coerceIn(0.03f, 0.50f))
            .putFloat("${key.name}_hr", heightRatio.coerceIn(0.04f, 0.50f))
            .putInt("${key.name}_fw", sourceFrameWidth.coerceAtLeast(320))
            .putInt("${key.name}_fh", sourceFrameHeight.coerceAtLeast(240))
            .putLong("${key.name}_at", now)
            .apply()

        val updated = ButtonTemplateInfo(
            key = key,
            isCaptured = true,
            imagePath = outFile.absolutePath,
            anchorXRatio = anchorXRatio.coerceIn(0.02f, 0.98f),
            anchorYRatio = anchorYRatio.coerceIn(0.02f, 0.98f),
            widthRatio = widthRatio.coerceIn(0.03f, 0.50f),
            heightRatio = heightRatio.coerceIn(0.04f, 0.50f),
            sourceFrameWidth = sourceFrameWidth.coerceAtLeast(320),
            sourceFrameHeight = sourceFrameHeight.coerceAtLeast(240),
            capturedAt = now
        )
        _templatesFlow.update { current -> current + (key to updated) }
        return updated
    }

    fun loadTemplateBitmap(key: ButtonTemplateKey): Bitmap? {
        val file = templateFile(key)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun updateLastMatch(key: ButtonTemplateKey, confidence: Float) {
        _templatesFlow.update { current ->
            val existing = current[key] ?: ButtonTemplateInfo(key)
            current + (key to existing.copy(
                lastMatchConfidence = confidence,
                lastMatchedAt = System.currentTimeMillis()
            ))
        }
    }

    fun deleteTemplate(key: ButtonTemplateKey) {
        val file = templateFile(key)
        if (file.exists()) file.delete()
        prefs.edit()
            .remove("${key.name}_ax")
            .remove("${key.name}_ay")
            .remove("${key.name}_wr")
            .remove("${key.name}_hr")
            .remove("${key.name}_fw")
            .remove("${key.name}_fh")
            .remove("${key.name}_at")
            .apply()
        _templatesFlow.update { current ->
            current + (key to ButtonTemplateInfo(key = key))
        }
    }

    fun missingRequiredTemplates(): List<ButtonTemplateKey> {
        val map = _templatesFlow.value
        return ButtonTemplateKey.entries.filter { key ->
            key.isRequiredForFogLoop && (map[key]?.isCaptured != true)
        }
    }
}
