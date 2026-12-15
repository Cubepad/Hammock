package app.hammock.ui.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.graphics.fonts.FontStyle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.layout.ContentScale
import androidx.glance.layout.size
import androidx.glance.unit.ColorProvider
import app.hammock.R
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

/** The widget's type styles, matching the app's: DM Sans for headings, Figtree for the rest. */
enum class WidgetTextStyle(
    internal val font: Int,
    internal val weight: Int,
    internal val sizeSp: Float,
    internal val tracking: Float = 0f
) {
    Heading(R.font.dm_sans, 700, 24f, tracking = -0.01f),
    PosterTitle(R.font.dm_sans, 700, 17f, tracking = -0.01f),
    Title(R.font.figtree, 600, 15f),
    Label(R.font.figtree, 500, 12f),
    Count(R.font.figtree, 700, 12f)
}

/**
 * Text in the app's own fonts. The home screen draws widgets in its own process and won't load an
 * app's font files, so a plain Glance Text always falls back to the system font. This draws the
 * words here and sends them as a white picture, tinted with [color] so it still follows light and
 * dark. Sizes are in sp, so the system font size applies.
 *
 * The picture is silent unless [describe] is set: rows already read out their whole contents.
 */
@Composable
fun WidgetText(
    text: String,
    style: WidgetTextStyle,
    color: ColorProvider,
    maxWidth: Dp,
    maxLines: Int = 1,
    describe: Boolean = false
) {
    if (text.isBlank() || maxWidth <= 0.dp) return
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val bitmap = drawText(context, text, style, (maxWidth.value * density).toInt().coerceAtLeast(1), maxLines)
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = text.takeIf { describe },
        contentScale = ContentScale.FillBounds,
        colorFilter = ColorFilter.tint(color),
        modifier = GlanceModifier.size((bitmap.width / density).dp, (bitmap.height / density).dp)
    )
}

private fun drawText(context: Context, text: String, style: WidgetTextStyle, maxWidth: Int, maxLines: Int): Bitmap {
    val metrics = context.resources.displayMetrics
    val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG or TextPaint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = typeface(context, style)
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, style.sizeSp, metrics)
        letterSpacing = style.tracking
        color = Color.WHITE
    }
    // Only as wide as the words need, so the picture stays small.
    val width = ceil(Layout.getDesiredWidth(text, paint)).toInt().coerceIn(1, maxWidth)
    val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setMaxLines(maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .setIncludePad(false)
        .build()
    return createBitmap(width, layout.height.coerceAtLeast(1)).also { layout.draw(Canvas(it)) }
}

private val typefaces = ConcurrentHashMap<WidgetTextStyle, Typeface>()

/** The bundled variable font at the style's weight, with the system's fonts behind it for other scripts. */
private fun typeface(context: Context, style: WidgetTextStyle): Typeface = typefaces.getOrPut(style) {
    val opticalSize = if (style.font == R.font.dm_sans) ", 'opsz' ${style.sizeSp}" else ""
    val font = Font.Builder(context.resources, style.font)
        .setFontVariationSettings("'wght' ${style.weight}$opticalSize")
        .setWeight(style.weight)
        .build()
    Typeface.CustomFallbackBuilder(FontFamily.Builder(font).build())
        .setStyle(FontStyle(style.weight, FontStyle.FONT_SLANT_UPRIGHT))
        .setSystemFallback("sans-serif")
        .build()
}
