package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.model.PencilStudioConfig
import com.example.model.SketchFilterPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class PencilSketchFilterEngine(private val context: Context) {

    suspend fun applyFilter(
        source: Bitmap,
        config: PencilStudioConfig,
        maxEdgePx: Int = 960,
    ): Bitmap = withContext(Dispatchers.Default) {
        val scaled = scaleDownIfNeeded(source, maxEdgePx)
        if (config.preset == SketchFilterPreset.ORIGINAL && !config.invertInk) {
            return@withContext scaled
        }

        val w = scaled.width
        val h = scaled.height
        val count = w * h
        val pixels = IntArray(count)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)

        val lum = FloatArray(count)
        for (i in 0 until count) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            lum[i] = 0.299f * r + 0.587f * g + 0.114f * b
        }

        val radius = when (config.preset) {
            SketchFilterPreset.GRAPHITE_PENCIL -> (3 + config.lineStrength * 4f).toInt().coerceIn(2, 12)
            SketchFilterPreset.CHARCOAL_NOIR -> (4 + config.lineStrength * 5f).toInt().coerceIn(3, 14)
            else -> (2 + config.lineStrength * 3f).toInt().coerceIn(2, 10)
        }

        // Inverted luminance blurred for Color-Dodge graphite extraction
        val inv = FloatArray(count) { 255f - lum[it] }
        val blurredInv = separableBoxBlur(inv, w, h, radius)
        val edges = computeSobelEdges(lum, w, h)

        val outPixels = IntArray(count)
        val contrast = config.contrast.coerceIn(0.5f, 2.4f)
        val lineGain = config.lineStrength.coerceIn(0.3f, 2.2f)
        val tex = config.textureIntensity.coerceIn(0f, 1f)

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val i = rowOffset + x
                val l = lum[i]
                val bInv = blurredInv[i]
                val dodge = if (bInv >= 254.5f) 255f else min(255f, (l * 256f) / (256f - bInv))
                val edge = min(255f, edges[i] * lineGain)

                // Deterministic sketchbook paper grain (-12..+12)
                val hash = ((x * 73856093) xor (y * 19349663)) and 0xFF
                val grain = ((hash / 255f) - 0.5f) * 34f * tex

                val rawShade: Float = when (config.preset) {
                    SketchFilterPreset.ORIGINAL -> l
                    SketchFilterPreset.GRAPHITE_PENCIL -> {
                        val combined = dodge * 0.78f + (255f - edge) * 0.22f
                        applyContrast(combined + grain, contrast)
                    }
                    SketchFilterPreset.MANGA_INK -> {
                        val inkLine = 255f - min(255f, edge * 1.45f)
                        val tone = when {
                            l < 65f -> 30f
                            l < 135f -> if ((x % 4 == 0) && (y % 4 == 0)) 65f else 220f
                            else -> 248f
                        }
                        val v = min(inkLine, tone)
                        applyContrast(v + grain * 0.3f, contrast)
                    }
                    SketchFilterPreset.CHARCOAL_NOIR -> {
                        val darkBase = dodge * 0.65f + l * 0.35f - edge * 0.35f
                        applyContrast(darkBase + grain * 1.3f, contrast * 1.25f)
                    }
                    SketchFilterPreset.CROSSHATCH_SKETCH -> {
                        var hatch = 248f - edge * 0.85f
                        val d1 = ((x + y) % 7) == 0
                        val d2 = ((x - y + h * 4) % 7) == 0
                        val d3 = (y % 6) == 0
                        if (l < 190f && d1) hatch -= (55f + 75f * tex)
                        if (l < 125f && d2) hatch -= (65f + 85f * tex)
                        if (l < 70f && d3) hatch -= 70f
                        applyContrast(hatch + grain * 0.4f, contrast)
                    }
                    SketchFilterPreset.CYAN_BLUEPRINT -> {
                        val lineIntensity = min(255f, edge * 1.3f + (255f - dodge) * 0.45f)
                        val boosted = applyContrast(lineIntensity, contrast).coerceIn(0f, 255f)
                        val finalLine = if (config.invertInk) 255f - boosted else boosted
                        val factor = finalLine / 255f
                        val r = (8 + factor * 18f).toInt().coerceIn(0, 255)
                        val g = (14 + factor * 208f).toInt().coerceIn(0, 255)
                        val b = (28 + factor * 227f).toInt().coerceIn(0, 255)
                        outPixels[i] = Color.rgb(r, g, b)
                        continue
                    }
                }

                val clamped = rawShade.coerceIn(0f, 255f)
                val finalL = if (config.invertInk) 255f - clamped else clamped
                val gray = finalL.toInt().coerceIn(0, 255)
                // Warm archival ivory paper tint on graphite/charcoal presets
                if (!config.invertInk && (config.preset == SketchFilterPreset.GRAPHITE_PENCIL || config.preset == SketchFilterPreset.CHARCOAL_NOIR)) {
                    val r = min(255, (gray * 1.01f).toInt())
                    val g = gray
                    val b = max(0, (gray * 0.96f).toInt())
                    outPixels[i] = Color.rgb(r, g, b)
                } else {
                    outPixels[i] = Color.rgb(gray, gray, gray)
                }
            }
        }

        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, w, 0, 0, w, h)
        }
    }

    fun loadBitmapFromUriOrPath(uriOrPath: String): Bitmap? {
        return runCatching {
            if (uriOrPath.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(uriOrPath))?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } else {
                BitmapFactory.decodeFile(uriOrPath)
            }
        }.getOrNull()
    }

    fun saveSketchToInternalFile(bitmap: Bitmap, tag: String = "sketch"): File {
        val dir = File(context.filesDir, "sketches").apply { mkdirs() }
        val cleanTag = tag.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(32).ifBlank { "sketch" }
        val file = File(dir, "${cleanTag}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        return file
    }

    fun saveSketchToPicturesGallery(bitmap: Bitmap, title: String): Result<Uri> {
        return runCatching {
            val clean = title.replace(Regex("[^a-zA-Z0-9_\\-\\u0600-\\u06FF ]"), "_")
                .take(36).ifBlank { "NEGM_Pencil_Sketch" } + "_${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, clean)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NEGM_AI_STUDIO")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Failed to create MediaStore image entry")
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                uri
            } else {
                val picDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                val appDir = File(picDir, "NEGM_AI_STUDIO").apply { mkdirs() }
                val dest = File(appDir, clean)
                FileOutputStream(dest).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                Uri.fromFile(dest)
            }
        }
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(src.width, src.height)
        if (longest <= maxEdge) return src
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val nw = (src.width * ratio).toInt().coerceAtLeast(16)
        val nh = (src.height * ratio).toInt().coerceAtLeast(16)
        return Bitmap.createScaledBitmap(src, nw, nh, true)
    }

    private fun applyContrast(value: Float, contrast: Float): Float {
        return (((value - 128f) * contrast) + 128f).coerceIn(0f, 255f)
    }

    private fun separableBoxBlur(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val temp = FloatArray(src.size)
        val dst = FloatArray(src.size)
        val win = radius * 2 + 1

        // Horizontal pass
        for (y in 0 until h) {
            val row = y * w
            var sum = 0f
            for (k in -radius..radius) {
                sum += src[row + k.coerceIn(0, w - 1)]
            }
            for (x in 0 until w) {
                temp[row + x] = sum / win
                val removeIdx = (x - radius).coerceIn(0, w - 1)
                val addIdx = (x + radius + 1).coerceIn(0, w - 1)
                sum += src[row + addIdx] - src[row + removeIdx]
            }
        }

        // Vertical pass
        for (x in 0 until w) {
            var sum = 0f
            for (k in -radius..radius) {
                sum += temp[k.coerceIn(0, h - 1) * w + x]
            }
            for (y in 0 until h) {
                dst[y * w + x] = sum / win
                val removeIdx = (y - radius).coerceIn(0, h - 1)
                val addIdx = (y + radius + 1).coerceIn(0, h - 1)
                sum += temp[addIdx * w + x] - temp[removeIdx * w + x]
            }
        }
        return dst
    }

    private fun computeSobelEdges(lum: FloatArray, w: Int, h: Int): FloatArray {
        val out = FloatArray(lum.size)
        for (y in 1 until h - 1) {
            val rowM = (y - 1) * w
            val rowC = y * w
            val rowP = (y + 1) * w
            for (x in 1 until w - 1) {
                val tl = lum[rowM + x - 1]
                val tc = lum[rowM + x]
                val tr = lum[rowM + x + 1]
                val ml = lum[rowC + x - 1]
                val mr = lum[rowC + x + 1]
                val bl = lum[rowP + x - 1]
                val bc = lum[rowP + x]
                val br = lum[rowP + x + 1]

                val gx = -tl + tr - 2f * ml + 2f * mr - bl + br
                val gy = -tl - 2f * tc - tr + bl + 2f * bc + br
                out[rowC + x] = min(255f, sqrt(gx * gx + gy * gy) * 0.65f)
            }
        }
        return out
    }
}
