package app.hammock.ui.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The pictures behind the widget's cards. A home screen can't blur or draw paths for an app, so
 * they are drawn here and sent as small bitmaps.
 */

/** Background size: it is one soft blur, so the home screen can stretch it without it showing. */
private const val BACKDROP_WIDTH = 64
private const val BACKDROP_ZOOM = 1.5f
private const val BLUR_RADIUS = 3
private const val BLUR_PASSES = 3
private const val POSTER_ALPHA = 140
private const val SATURATION = 1.5f

private const val SHADE_LIGHTNESS = 0.30f
private const val GREY = 0.10f
private const val MIN_SATURATION = 0.35f
private const val MAX_SATURATION = 0.72f

/** The brightest a card may get. White text on it stays above 4.5 to 1, even slightly see-through. */
internal const val MAX_LUMINANCE = 0.14
private const val GAMMA = 2.4

/** The card's own colour: the poster's hue, always dark enough and never muddy. */
internal fun cardColour(seed: Int): Int {
    val hsl = FloatArray(3).also { ColorUtils.colorToHSL(seed, it) }
    // A black and white poster keeps its grey.
    if (hsl[1] > GREY) hsl[1] = hsl[1].coerceIn(MIN_SATURATION, MAX_SATURATION)
    hsl[2] = SHADE_LIGHTNESS
    return ColorUtils.HSLToColor(hsl)
}

/** The poster, blurred over the card's colour and darkening downwards, for a card [aspect] times as wide as tall. */
internal fun backdrop(poster: Bitmap?, colour: Int, aspect: Float): Bitmap {
    val width = BACKDROP_WIDTH
    val height = (width / aspect).roundToInt().coerceIn(1, width * 4)
    val art = createBitmap(width, height)
    val canvas = Canvas(art)
    canvas.drawColor(colour)
    if (poster != null) {
        val source = cropRect(poster.width, poster.height, aspect, bias = 0.5f)
        source.inset(
            (source.width() * (1 - 1 / BACKDROP_ZOOM) / 2).toInt(),
            (source.height() * (1 - 1 / BACKDROP_ZOOM) / 2).toInt()
        )
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(SATURATION) })
            alpha = POSTER_ALPHA
        }
        canvas.drawBitmap(poster, source, Rect(0, 0, width, height), paint)
    }
    val pixels = IntArray(width * height)
    art.getPixels(pixels, 0, width, 0, 0, width, height)
    repeat(BLUR_PASSES) {
        blur(pixels, count = height, length = width, step = 1, stride = width)
        blur(pixels, count = width, length = height, step = width, stride = 1)
    }
    art.setPixels(pixels, 0, width, 0, 0, width, height)
    val shade = Paint().apply {
        shader = LinearGradient(
            0f,
            0f,
            width * 0.3f,
            height.toFloat(),
            Color.argb(20, 0, 0, 0),
            Color.argb(107, 0, 0, 0),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), shade)
    art.getPixels(pixels, 0, width, 0, 0, width, height)
    for (i in pixels.indices) pixels[i] = dimmed(pixels[i])
    art.setPixels(pixels, 0, width, 0, 0, width, height)
    return art
}

/** One box blur along [count] lines of [length] pixels, repeating the edge pixels outwards. */
private fun blur(pixels: IntArray, count: Int, length: Int, step: Int, stride: Int) {
    val line = IntArray(length)
    val window = BLUR_RADIUS * 2 + 1
    for (n in 0 until count) {
        val start = n * stride
        for (i in 0 until length) line[i] = pixels[start + i * step]
        for (i in 0 until length) {
            var r = 0
            var g = 0
            var b = 0
            for (d in -BLUR_RADIUS..BLUR_RADIUS) {
                val c = line[(i + d).coerceIn(0, length - 1)]
                r += Color.red(c)
                g += Color.green(c)
                b += Color.blue(c)
            }
            pixels[start + i * step] = Color.rgb(r / window, g / window, b / window)
        }
    }
}

/** [colour], darkened only if it is too bright for white text. */
private fun dimmed(colour: Int): Int {
    val luminance = ColorUtils.calculateLuminance(colour)
    if (luminance <= MAX_LUMINANCE) return colour
    val keep = (MAX_LUMINANCE / luminance).pow(1 / GAMMA)
    return Color.rgb(
        (Color.red(colour) * keep).toInt(),
        (Color.green(colour) * keep).toInt(),
        (Color.blue(colour) * keep).toInt()
    )
}

/** The largest part of a [width] by [height] picture with this [aspect]; [bias] 0 keeps the top, 1 the bottom. */
internal fun cropRect(width: Int, height: Int, aspect: Float, bias: Float): Rect {
    val cropWidth = minOf(width.toFloat(), height * aspect).roundToInt().coerceAtLeast(1)
    val cropHeight = minOf(height.toFloat(), width / aspect).roundToInt().coerceAtLeast(1)
    val left = (width - cropWidth) / 2
    val top = ((height - cropHeight) * bias).roundToInt()
    return Rect(left, top, left + cropWidth, top + cropHeight)
}

internal fun crop(poster: Bitmap, aspect: Float, bias: Float): Bitmap {
    val part = cropRect(poster.width, poster.height, aspect, bias)
    return Bitmap.createBitmap(poster, part.left, part.top, part.width(), part.height())
}

private const val WAVE_HEIGHT = 2.6f
private const val WAVE_PACE = 5.2f
private const val WAVE_SHORTEST = 14f
private const val WAVE_STEP = 1f
private const val WAVE_GAP = 10f
private const val STROKE = 5f
private const val TRACK_ALPHA = 77

/** The app's wavy progress line, [width] by [height] dp: a wave for what's done and a faint line for the rest. */
internal fun waveBar(fraction: Float, width: Float, height: Float, density: Float): Bitmap {
    val bitmap = createBitmap((width * density).roundToInt().coerceAtLeast(1), (height * density).roundToInt())
    val canvas = Canvas(bitmap).apply { scale(density, density) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.WHITE
    }
    val from = STROKE / 2
    val to = width - from
    val middle = height / 2
    val done = fraction.coerceIn(0f, 1f)
    if (done >= 1f) {
        canvas.drawLine(from, middle, to, middle, paint)
        return bitmap
    }
    var trackFrom = from
    if (done > 0f) {
        // Even one episode in shows as a wave rather than a dot.
        val end = (from + (to - from) * done).coerceIn(minOf(WAVE_SHORTEST, to), to)
        val path = Path().apply { moveTo(from, middle) }
        var x = from
        while (x < end) {
            x = minOf(x + WAVE_STEP, end)
            path.lineTo(x, middle + WAVE_HEIGHT * sin((x - from) / WAVE_PACE))
        }
        canvas.drawPath(path, paint)
        trackFrom = end + WAVE_GAP
    }
    if (trackFrom < to) {
        paint.alpha = TRACK_ALPHA
        canvas.drawLine(trackFrom, middle, to, middle, paint)
    }
    return bitmap
}
