package com.quranforwomen.app.ui.draw

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextPainter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/*
 * A small drawing kit with the shape of android.graphics, built on Compose graphics, so the
 * card pictures draw the same way on Android and iPhone. Colours are ARGB ints as on Android.
 * Text is laid out at a density of 1, so sizes are pixels.
 */

typealias Bitmap = ImageBitmap

object Bitmaps {
    enum class Config { ARGB_8888 }
    fun createBitmap(width: Int, height: Int, config: Config = Config.ARGB_8888): Bitmap = ImageBitmap(width, height)
}

/** The font resolver for card text. The app's root screen sets it once. */
object CardFonts {
    var resolver: FontFamily.Resolver? = null
    /** The Quran's Arabic face. */
    var arabic: FontFamily = FontFamily.Serif

    /**
     * A fresh measurer for each use: cards are drawn on several background threads at once,
     * and a TextMeasurer and its cache must not be shared between threads.
     */
    internal fun measurer(): TextMeasurer {
        val r = resolver ?: error("Card fonts are not ready")
        return TextMeasurer(r, Density(1f), LayoutDirection.Ltr, cacheSize = 0)
    }
}

class RectF(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    internal fun rect() = Rect(left, top, right, bottom)
    fun width() = right - left
    fun height() = bottom - top
}

fun interface Shader {
    fun make(): androidx.compose.ui.graphics.Shader

    enum class TileMode { CLAMP, MIRROR, REPEAT }
}

private fun Shader.TileMode.compose() = when (this) {
    Shader.TileMode.CLAMP -> TileMode.Clamp
    Shader.TileMode.MIRROR -> TileMode.Mirror
    Shader.TileMode.REPEAT -> TileMode.Repeated
}

internal fun argb(c: Int) = Color(c)

class LinearGradient private constructor(private val build: () -> androidx.compose.ui.graphics.Shader) : Shader {
    constructor(x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, positions: FloatArray?, tile: Shader.TileMode) :
        this({ LinearGradientShader(Offset(x0, y0), Offset(x1, y1), colors.map(::argb), positions?.toList(), tile.compose()) })

    constructor(x0: Float, y0: Float, x1: Float, y1: Float, color0: Int, color1: Int, tile: Shader.TileMode) :
        this(x0, y0, x1, y1, intArrayOf(color0, color1), null, tile)

    private val shader by lazy(build)
    override fun make() = shader
}

class RadialGradient(cx: Float, cy: Float, radius: Float, colors: IntArray, positions: FloatArray?, tile: Shader.TileMode) : Shader {
    private val shader by lazy { RadialGradientShader(Offset(cx, cy), radius, colors.map(::argb), positions?.toList(), tile.compose()) }
    override fun make() = shader
}

open class Paint(@Suppress("UNUSED_PARAMETER") flags: Int = 0) {
    internal val p = androidx.compose.ui.graphics.Paint().apply { isAntiAlias = true }

    var color: Int = 0xFF000000.toInt()
        set(value) {
            field = value
            p.color = argb(value)
        }
    /** 0 to 255, as on Android. */
    var alpha: Int
        get() = (p.alpha * 255).toInt()
        set(value) { p.alpha = value.coerceIn(0, 255) / 255f }
    var shader: Shader? = null
        set(value) {
            field = value
            val a = p.alpha
            p.shader = value?.make()
            p.alpha = a
        }
    var strokeWidth: Float
        get() = p.strokeWidth
        set(value) { p.strokeWidth = value }
    var style: Style = Style.FILL
        set(value) {
            field = value
            p.style = if (value == Style.STROKE) PaintingStyle.Stroke else PaintingStyle.Fill
        }
    var strokeCap: Cap = Cap.BUTT
        set(value) {
            field = value
            p.strokeCap = when (value) { Cap.ROUND -> StrokeCap.Round; Cap.SQUARE -> StrokeCap.Square; Cap.BUTT -> StrokeCap.Butt }
        }
    var textAlign: Align = Align.LEFT
    internal var shadowRadius = 0f
    internal var shadowDy = 0f
    internal var shadowColor = 0

    /** A soft shadow under the next round rect. */
    fun setShadowLayer(radius: Float, dx: Float, dy: Float, color: Int) {
        shadowRadius = radius; shadowDy = dy; shadowColor = color
    }

    enum class Style { FILL, STROKE, FILL_AND_STROKE }
    enum class Cap { BUTT, ROUND, SQUARE }
    enum class Align { LEFT, CENTER, RIGHT }

    companion object {
        const val ANTI_ALIAS_FLAG = 1
    }
}

class Typeface private constructor(val family: FontFamily, val weight: FontWeight, val italic: Boolean) {
    companion object {
        const val NORMAL = 0
        const val BOLD = 1
        const val ITALIC = 2
        const val BOLD_ITALIC = 3
        val DEFAULT = Typeface(FontFamily.SansSerif, FontWeight.Normal, false)
        val SANS_SERIF = DEFAULT
        val SERIF = Typeface(FontFamily.Serif, FontWeight.Normal, false)
        val ARABIC get() = Typeface(CardFonts.arabic, FontWeight.Normal, false)
        fun create(base: Typeface, style: Int) =
            Typeface(base.family, if (style and BOLD != 0) FontWeight.Bold else FontWeight.Normal, style and ITALIC != 0)
    }
}

class TextPaint(flags: Int = 0) : Paint(flags) {
    var typeface: Typeface = Typeface.DEFAULT
    var textSize: Float = 12f
    /** In ems, as on Android. */
    var letterSpacing: Float = 0f

    internal fun style(align: TextAlign = TextAlign.Start, rtl: Boolean = false, lineHeightPx: Float? = null) = TextStyle(
        color = argb(color).copy(alpha = p.alpha),
        fontSize = textSize.sp,
        fontFamily = typeface.family,
        fontWeight = typeface.weight,
        fontStyle = if (typeface.italic) FontStyle.Italic else FontStyle.Normal,
        letterSpacing = letterSpacing.em,
        textAlign = align,
        textDirection = if (rtl) TextDirection.Rtl else TextDirection.ContentOrLtr,
        lineHeight = lineHeightPx?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
        lineHeightStyle = lineHeightPx?.let { LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None) },
    )

    private fun single(text: String): TextLayoutResult =
        CardFonts.measurer().measure(text, style(), maxLines = 1, softWrap = false)

    fun measureText(text: String): Float = single(text).size.width.toFloat()

    /** The ink box of a line drawn at baseline 0 (top is negative). */
    fun getTextBounds(text: String, start: Int, end: Int, bounds: IntRect) {
        val r = single(text.substring(start, end))
        val base = r.firstBaseline
        bounds.left = 0
        bounds.right = r.size.width
        bounds.top = (-base).toInt()
        bounds.bottom = (r.size.height - base).toInt()
    }
}

/** Android's Rect, for text bounds. */
class IntRect(var left: Int = 0, var top: Int = 0, var right: Int = 0, var bottom: Int = 0) {
    fun exactCenterY(): Float = (top + bottom) / 2f
    fun exactCenterX(): Float = (left + right) / 2f
    fun width() = right - left
    fun height() = bottom - top
}

class Path {
    internal val p = androidx.compose.ui.graphics.Path()

    fun moveTo(x: Float, y: Float) = p.moveTo(x, y)
    fun lineTo(x: Float, y: Float) = p.lineTo(x, y)
    fun quadTo(x1: Float, y1: Float, x2: Float, y2: Float) = p.quadraticTo(x1, y1, x2, y2)
    fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) = p.cubicTo(x1, y1, x2, y2, x3, y3)
    fun close() = p.close()
    private fun Direction.compose() =
        if (this == Direction.CW) androidx.compose.ui.graphics.Path.Direction.Clockwise
        else androidx.compose.ui.graphics.Path.Direction.CounterClockwise

    /** Rects added in opposite directions cut a hole, whatever the fill rule. */
    fun addRect(l: Float, t: Float, r: Float, b: Float, dir: Direction = Direction.CW) = p.addRect(Rect(l, t, r, b), dir.compose())
    fun addRoundRect(rect: RectF, rx: Float, ry: Float, dir: Direction = Direction.CW) =
        p.addRoundRect(RoundRect(rect.rect(), CornerRadius(rx, ry)), dir.compose())
    fun addCircle(cx: Float, cy: Float, r: Float, dir: Direction = Direction.CW) = p.addOval(Rect(cx - r, cy - r, cx + r, cy + r))
    fun addOval(rect: RectF, dir: Direction = Direction.CW) = p.addOval(rect.rect())

    enum class Direction { CW, CCW }
}

class Canvas(bitmap: Bitmap) {
    private val c = androidx.compose.ui.graphics.Canvas(bitmap)
    val width = bitmap.width
    val height = bitmap.height

    fun save() = c.save()
    fun restore() = c.restore()
    fun translate(dx: Float, dy: Float) = c.translate(dx, dy)
    fun rotate(degrees: Float) = c.rotate(degrees)
    fun rotate(degrees: Float, px: Float, py: Float) {
        c.translate(px, py); c.rotate(degrees); c.translate(-px, -py)
    }
    fun scale(sx: Float, sy: Float) = c.scale(sx, sy)
    fun clipPath(path: Path) = c.clipPath(path.p)
    fun clipRect(l: Float, t: Float, r: Float, b: Float) = c.clipRect(l, t, r, b)

    fun drawColor(color: Int) = c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { this.color = color }.p)
    fun drawRect(l: Float, t: Float, r: Float, b: Float, paint: Paint) = c.drawRect(l, t, r, b, paint.p)
    fun drawRect(rect: RectF, paint: Paint) = c.drawRect(rect.left, rect.top, rect.right, rect.bottom, paint.p)
    fun drawLine(x0: Float, y0: Float, x1: Float, y1: Float, paint: Paint) {
        val wasStroke = paint.p.style
        paint.p.style = PaintingStyle.Stroke
        c.drawLine(Offset(x0, y0), Offset(x1, y1), paint.p)
        paint.p.style = wasStroke
    }
    fun drawCircle(cx: Float, cy: Float, r: Float, paint: Paint) = c.drawCircle(Offset(cx, cy), r, paint.p)
    fun drawOval(rect: RectF, paint: Paint) = c.drawOval(rect.left, rect.top, rect.right, rect.bottom, paint.p)
    fun drawPath(path: Path, paint: Paint) = c.drawPath(path.p, paint.p)
    fun drawRoundRect(rect: RectF, rx: Float, ry: Float, paint: Paint) {
        if (paint.shadowRadius > 0f) {
            // A soft shadow from stacked, faint, growing rounded rects.
            val steps = 14
            val shadow = androidx.compose.ui.graphics.Paint().apply { isAntiAlias = true }
            val base = argb(paint.shadowColor)
            for (i in steps downTo 1) {
                val grow = paint.shadowRadius * i / steps
                shadow.color = base.copy(alpha = base.alpha / steps * 1.6f)
                c.drawRoundRect(
                    rect.left - grow, rect.top - grow + paint.shadowDy, rect.right + grow, rect.bottom + grow + paint.shadowDy,
                    rx + grow, ry + grow, shadow,
                )
            }
        }
        c.drawRoundRect(rect.left, rect.top, rect.right, rect.bottom, rx, ry, paint.p)
    }
    fun drawBitmap(bitmap: Bitmap, x: Float, y: Float, paint: Paint?) =
        c.drawImage(bitmap, Offset(x, y), paint?.p ?: androidx.compose.ui.graphics.Paint())
    fun drawBitmap(bitmap: Bitmap, src: androidx.compose.ui.unit.IntRect?, dst: RectF, paint: Paint?) =
        c.drawImageRect(
            bitmap,
            srcOffset = androidx.compose.ui.unit.IntOffset(src?.left ?: 0, src?.top ?: 0),
            srcSize = androidx.compose.ui.unit.IntSize(src?.width ?: bitmap.width, src?.height ?: bitmap.height),
            dstOffset = androidx.compose.ui.unit.IntOffset(dst.left.toInt(), dst.top.toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(dst.width().toInt(), dst.height().toInt()),
            paint = paint?.p ?: androidx.compose.ui.graphics.Paint(),
        )

    /** One line of text with its baseline at [y]; [x] is the start, centre or end by the paint's alignment. */
    fun drawText(text: String, x: Float, y: Float, paint: TextPaint) {
        val r = CardFonts.measurer().measure(text, paint.style(), maxLines = 1, softWrap = false)
        val left = when (paint.textAlign) {
            Paint.Align.LEFT -> x
            Paint.Align.CENTER -> x - r.size.width / 2f
            Paint.Align.RIGHT -> x - r.size.width
        }
        c.save()
        c.translate(left, y - r.firstBaseline)
        TextPainter.paint(c, r)
        c.restore()
    }

    internal fun paintLayout(r: TextLayoutResult) = TextPainter.paint(c, r)
}

object Layout {
    enum class Alignment { ALIGN_NORMAL, ALIGN_CENTER, ALIGN_OPPOSITE }
}

enum class TextDirectionHeuristics { RTL, LTR, FIRSTSTRONG_LTR;
    companion object
}

/** Wrapped, aligned text of a fixed width, as Android's StaticLayout. */
class StaticLayout private constructor(private val result: TextLayoutResult) {
    val height: Int get() = result.size.height
    val width: Int get() = result.size.width
    val lineCount: Int get() = result.lineCount
    fun getLineWidth(line: Int): Float = result.getLineRight(line) - result.getLineLeft(line)
    fun draw(canvas: Canvas) = canvas.paintLayout(result)

    class Builder private constructor(private val text: String, private val paint: TextPaint, private val width: Int) {
        private var align = Layout.Alignment.ALIGN_NORMAL
        private var rtl = false
        private var spacingAdd = 0f
        private var maxLines = Int.MAX_VALUE

        fun setAlignment(a: Layout.Alignment) = apply { align = a }
        fun setTextDirection(d: TextDirectionHeuristics) = apply { rtl = d == TextDirectionHeuristics.RTL }
        fun setLineSpacing(add: Float, mult: Float) = apply { spacingAdd = add }
        fun setIncludePad(include: Boolean) = this
        fun setMaxLines(n: Int) = apply { maxLines = n }

        fun build(): StaticLayout {
            val m = CardFonts.measurer()
            val textAlign = when (align) {
                Layout.Alignment.ALIGN_CENTER -> TextAlign.Center
                Layout.Alignment.ALIGN_OPPOSITE -> TextAlign.End
                Layout.Alignment.ALIGN_NORMAL -> TextAlign.Start
            }
            // The natural line height of this face and size, plus the extra spacing.
            val natural = m.measure("Ag", paint.style(rtl = rtl), maxLines = 1).size.height.toFloat()
            val lineHeight = if (spacingAdd != 0f) natural + spacingAdd else null
            val result = m.measure(
                text,
                paint.style(textAlign, rtl, lineHeight),
                maxLines = maxLines,
                constraints = Constraints.fixedWidth(width.coerceAtLeast(1)),
            )
            return StaticLayout(result)
        }

        companion object {
            fun obtain(text: CharSequence, start: Int, end: Int, paint: TextPaint, width: Int) =
                Builder(text.subSequence(start, end).toString(), paint, width)
        }
    }
}

/** The picture as PNG bytes. */
expect fun Bitmap.encodePng(): ByteArray
