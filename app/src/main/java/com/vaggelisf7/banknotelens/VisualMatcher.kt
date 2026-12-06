package com.vaggelisf7.banknotelens

import android.content.Context
import androidx.camera.core.ImageProxy
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.sqrt

object VisualMatcher {
    data class Match(val label: String, val distance: Float)

    // Compact 16x16 normalized luminance descriptor. It is intentionally a
    // lightweight offline baseline, not a trained banknote-recognition model.
    fun describe(image: ImageProxy): FloatArray {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val width = image.width
        val height = image.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val data = ByteArray(buffer.remaining())
        buffer.get(data)
        val values = FloatArray(256)
        val left = (width * 0.12f).toInt()
        val top = (height * 0.12f).toInt()
        val cropW = (width * 0.76f).toInt().coerceAtLeast(1)
        val cropH = (height * 0.76f).toInt().coerceAtLeast(1)
        var k = 0
        for (gy in 0 until 16) {
            for (gx in 0 until 16) {
                val x = (left + (gx + 0.5f) * cropW / 16f).toInt().coerceIn(0, width - 1)
                val y = (top + (gy + 0.5f) * cropH / 16f).toInt().coerceIn(0, height - 1)
                val index = y * rowStride + x * pixelStride
                values[k++] = if (index in data.indices) (data[index].toInt() and 0xff).toFloat() else 0f
            }
        }
        val mean = values.average().toFloat()
        var variance = 0f
        for (v in values) variance += (v - mean) * (v - mean)
        val std = sqrt(variance / values.size).coerceAtLeast(1f)
        for (i in values.indices) values[i] = ((values[i] - mean) / std).coerceIn(-3f, 3f) / 3f
        return values
    }

    fun save(context: Context, label: String, descriptor: FloatArray) {
        val prefs = context.getSharedPreferences("visual_samples", Context.MODE_PRIVATE)
        val array = JSONArray(prefs.getString("items", "[]"))
        val obj = JSONObject()
        obj.put("label", label)
        obj.put("descriptor", JSONArray().also { a -> descriptor.forEach { a.put(it.toDouble()) } })
        array.put(obj)
        prefs.edit().putString("items", array.toString()).apply()
    }

    fun count(context: Context): Int =
        runCatching { JSONArray(context.getSharedPreferences("visual_samples", Context.MODE_PRIVATE).getString("items", "[]")).length() }.getOrDefault(0)

    fun findBest(context: Context, query: FloatArray): Match? {
        val array = runCatching {
            JSONArray(context.getSharedPreferences("visual_samples", Context.MODE_PRIVATE).getString("items", "[]"))
        }.getOrNull() ?: return null
        var best: Match? = null
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val d = item.optJSONArray("descriptor") ?: continue
            if (d.length() != query.size) continue
            var sum = 0f
            for (j in query.indices) {
                val delta = query[j] - d.optDouble(j).toFloat()
                sum += delta * delta
            }
            val distance = sqrt(sum / query.size)
            if (best == null || distance < best.distance) {
                best = Match(item.optString("label", "Άγνωστο δείγμα"), distance)
            }
        }
        return best
    }
}
