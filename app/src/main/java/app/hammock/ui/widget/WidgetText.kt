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
    /** The widest card's next episode or place. */
    Lead(R.font.dm_sans, 600, 33f, tracking = -0.03f),

    /** The number beside the poster on the square card. */
    Number(R.font.dm_sans, 600, 27.5f, tracking = -0.035f),
    LargeTitle(R.font.dm_sans, 600, 19f, tracking = -0.01f),
    Title(R.font.dm_sans, 600, 17f, tracking = -0.01f),
    SmallTitle(R.font.dm_sans, 600, 16f, tracking = -0.01f),
    Button(R.font.figtree, 600, 15f),
    Strong(R.font.figtree, 600, 14f),
    Body(R.font.figtree, 500, 14f),
    Label(R.font.figtree, 500, 12.5f)
}

/**
 * Text in the app's own fonts. The home screen draws widgets in its own process and won't load an
 * app's font files, so a plain Glance Text always falls back to the system font. This draws the
 * words here and sends them as a white picture, tinted with [color] so it still follows light and
 * dark. Sizes follow the system font size up to [MAX_FONT_SCALE], since a card can't grow. With
 * [shrink], words that are a little too wide get smaller before they are cut off.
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
    shrink: Boolean = false,
    describe: Boolean = false
) {
    if (text.isBlank() || maxWidth <= 0.dp) return
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val room = (maxWidth.value * density).toInt().coerceAtLeast(1)
    val bitmap = drawText(context, text, style, room, maxLines, shrink)
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = text.takeIf { describe },
        contentScale = ContentScale.FillBounds,
        colorFilter = ColorFilter.tint(color),
        modifier = GlanceModifier.size((bitmap.width / density).dp, (bitmap.height / density).dp)
    )
}

/** The system font size, as far as the widget follows it. */
fun widgetFontScale(context: Context): Float = context.resources.configuration.fontScale.coerceAtMost(MAX_FONT_SCALE)

/** How wide [text] is drawn on one line. */
fun widgetTextWidth(context: Context, text: String, style: WidgetTextStyle): Dp =
    (Layout.getDesiredWidth(text, paint(context, style)) / context.resources.displayMetrics.density).dp

private fun paint(context: Context, style: WidgetTextStyle) =
    TextPaint(TextPaint.ANTI_ALIAS_FLAG or TextPaint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = typeface(context, style)
        textSize = style.sizeSp * widgetFontScale(context) * context.resources.displayMetrics.density
        letterSpacing = style.tracking
        color = Color.WHITE
    }

private fun drawText(
    context: Context,
    text: String,
    style: WidgetTextStyle,
    maxWidth: Int,
    maxLines: Int,
    shrink: Boolean
): Bitmap {
    val paint = paint(context, style)
    if (shrink) {
        val wanted = Layout.getDesiredWidth(text, paint)
        if (wanted > maxWidth) paint.textSize *= (maxWidth / wanted).coerceAtLeast(MIN_SHRINK)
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

private const val MAX_FONT_SCALE = 1.3f
private const val MIN_SHRINK = 0.7f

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
