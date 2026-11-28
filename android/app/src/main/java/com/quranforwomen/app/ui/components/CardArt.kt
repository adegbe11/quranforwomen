package com.quranforwomen.app.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.quranforwomen.app.R
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

/**
 * The two card designs, drawn on a plain Android canvas so the card on screen and the
 * picture she shares are the same drawing.
 *
 * Tile card: a deep green ground inside a cream border of rose rosettes and leaves, ruled in gold.
 * Mosque card: white, a band of gold leaf for the title, and a black skyline of domes and minarets.
 */
object CardArt {
    private val GOLD = intArrayOf(0xFF8A6A2B.toInt(), 0xFFE9CF8F.toInt(), 0xFFB8913F.toInt(), 0xFFF3E2B0.toInt(), 0xFF9C7A34.toInt())
    const val GREEN_TOP = 0xFF1F5B45.toInt()
    const val GREEN_BOTTOM = 0xFF0E3427.toInt()
    const val CREAM = 0xFFF6ECD8.toInt()
    const val GOLD_TEXT = 0xFFE2C27D.toInt()
    private const val BAND = 0xFFF3E6CC.toInt()
    private const val ROSE = 0xFFC86F80.toInt()
    private const val ROSE_DEEP = 0xFF8E3A4F.toInt()
    private const val LEAF = 0xFF5F8F66.toInt()
    const val INK = 0xFF1B1712.toInt()
    const val GOLD_INK = 0xFF8A6A2B.toInt()

    fun goldShader(x0: Float, y0: Float, x1: Float, y1: Float): Shader =
        LinearGradient(x0, y0, x1, y1, GOLD, null, Shader.TileMode.MIRROR)

    fun star(cx: Float, cy: Float, r: Float, points: Int = 8, inner: Float = 0.55f): Path = Path().apply {
        for (k in 0 until points * 2) {
            val a = Math.PI * k / points - Math.PI / 2
            val rr = if (k % 2 == 0) r else r * inner
            val x = cx + (rr * cos(a)).toFloat()
            val y = cy + (rr * sin(a)).toFloat()
            if (k == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    fun arabicTypeface(context: Context): Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.amiri_quran) }.getOrNull() ?: Typeface.SERIF

    // Tile card

    /** Where the words may start, measured from each edge, for a card [w] wide. */
    fun tileSideInset(w: Float) = w * 0.135f
    fun tileTopInset(w: Float) = w * 0.17f

    fun drawTileFrame(c: Canvas, w: Float, h: Float) {
        val u = w / 400f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Ground and a faint gold lattice.
        p.shader = LinearGradient(0f, 0f, w * 0.3f, h, GREEN_TOP, GREEN_BOTTOM, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        val gold = goldShader(0f, 0f, w, w * 0.35f)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = gold; strokeWidth = 0.7f * u; alpha = 22; strokeCap = Paint.Cap.ROUND }
        val cell = 40 * u
        for (s in Arabesque.lattice(w, h, cell, cell / 2, cell / 2)) c.drawLine(s[0], s[1], s[2], s[3], line)

        val m = 11 * u
        val bw = 24 * u
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = gold; style = Paint.Style.STROKE }
        // Outer hairline, then the cream band.
        rule.strokeWidth = 1.2f * u
        c.drawRect(m, m, w - m, h - m, rule)
        val b0 = m + 4 * u
        val b1 = b0 + bw
        p.color = BAND
        val band = Path().apply {
            addRect(b0, b0, w - b0, h - b0, Path.Direction.CW)
            addRect(b1, b1, w - b1, h - b1, Path.Direction.CCW)
        }
        c.drawPath(band, p)
        rule.strokeWidth = 1.4f * u
        c.drawRect(b0, b0, w - b0, h - b0, rule)
        c.drawRect(b1, b1, w - b1, h - b1, rule)

        // Rosettes and leaves along each side.
        val mid = (b0 + b1) / 2
        fun side(x0: Float, y0: Float, x1: Float, y1: Float, vertical: Boolean) {
            val len = if (vertical) y1 - y0 else x1 - x0
            val n = (len / (bw * 1.05f)).toInt().coerceAtLeast(1)
            val step = len / n
            for (i in 0 until n) {
                val t = step * (i + 0.5f)
                val cx = if (vertical) x0 else x0 + t
                val cy = if (vertical) y0 + t else y0
                if (i % 2 == 0) rosette(c, cx, cy, bw * 0.36f, u) else leaves(c, cx, cy, bw * 0.34f, vertical, u)
            }
        }
        side(b1, mid, w - b1, mid, false)
        side(b1, h - mid, w - b1, h - mid, false)
        side(mid, b1, mid, h - b1, true)
        side(w - mid, b1, w - mid, h - b1, true)
        // Corner blocks.
        for ((cx, cy) in listOf(mid to mid, w - mid to mid, mid to h - mid, w - mid to h - mid)) {
            p.color = ROSE_DEEP
            c.drawRect(cx - bw / 2, cy - bw / 2, cx + bw / 2, cy + bw / 2, p)
            c.drawRect(cx - bw / 2, cy - bw / 2, cx + bw / 2, cy + bw / 2, rule.apply { strokeWidth = 1.2f * u })
            c.drawPath(star(cx, cy, bw * 0.36f), Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = gold })
            p.color = CREAM
            c.drawCircle(cx, cy, bw * 0.09f, p)
        }
        // A crest at the top and the foot, like the medallion on a tiled arch.
        crest(c, w / 2, b1, bw, u, down = true)
        crest(c, w / 2, h - b1, bw, u, down = false)
        // Inner fine rule.
        rule.strokeWidth = 0.7f * u
        val i = b1 + 6 * u
        c.drawRect(i, i, w - i, h - i, rule)
    }

    private fun rosette(c: Canvas, cx: Float, cy: Float, r: Float, u: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (k in 0 until 6) {
            c.save()
            c.rotate(k * 60f, cx, cy)
            p.color = ROSE
            c.drawOval(RectF(cx - r * 0.28f, cy - r, cx + r * 0.28f, cy - r * 0.15f), p)
            c.restore()
        }
        p.shader = goldShader(cx - r, cy - r, cx + r, cy + r)
        c.drawCircle(cx, cy, r * 0.34f, p)
        p.shader = null
        p.color = ROSE_DEEP
        c.drawCircle(cx, cy, r * 0.13f, p)
    }

    private fun leaves(c: Canvas, cx: Float, cy: Float, r: Float, vertical: Boolean, u: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LEAF }
        for (angle in listOf(-40f, 40f, 140f, 220f)) {
            c.save()
            c.rotate(angle + if (vertical) 90f else 0f, cx, cy)
            c.drawOval(RectF(cx - r * 0.2f, cy - r * 0.95f, cx + r * 0.2f, cy - r * 0.2f), p)
            c.restore()
        }
        p.shader = goldShader(cx - r, cy - r, cx + r, cy + r)
        c.drawPath(star(cx, cy, r * 0.32f, points = 4, inner = 0.45f), p)
    }

    private fun crest(c: Canvas, cx: Float, edge: Float, bw: Float, u: Float, down: Boolean) {
        val wHalf = bw * 1.5f
        val depth = bw * 0.95f
        val dir = if (down) 1f else -1f
        val path = Path().apply {
            moveTo(cx - wHalf, edge)
            cubicTo(cx - wHalf * 0.7f, edge + dir * depth * 0.2f, cx - wHalf * 0.45f, edge + dir * depth, cx, edge + dir * depth)
            cubicTo(cx + wHalf * 0.45f, edge + dir * depth, cx + wHalf * 0.7f, edge + dir * depth * 0.2f, cx + wHalf, edge)
            close()
        }
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BAND })
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = goldShader(cx - wHalf, edge, cx + wHalf, edge + depth); style = Paint.Style.STROKE; strokeWidth = 1.3f * u
        })
        rosette(c, cx, edge + dir * depth * 0.45f, bw * 0.36f, u)
    }

    /**
     * The whole tile card as a picture: heading, Arabic, meaning, reference.
     * It grows taller for a long verse.
     */
    fun renderTileCard(context: Context, heading: String, arabic: String?, meaning: String?, reference: String, width: Int = 1080, large: Boolean = false): Bitmap {
        val w = width.toFloat()
        val u = w / 400f
        val side = tileSideInset(w)
        val textW = (w - 2 * side).toInt()
        fun layout(text: String, paint: TextPaint, spacing: Float, rtl: Boolean = false) =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, textW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR)
                .setLineSpacing(spacing, 1f)
                .setIncludePad(true)
                .build()

        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textSize = 12.5f * u; letterSpacing = 0.22f; color = GOLD_TEXT
        }
        val longText = (arabic?.length ?: 0) + (meaning?.length ?: 0) > 520
        val arabicPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = arabicTypeface(context); textSize = (if (longText) 20f else 25f) * u; color = CREAM
        }
        val meaningPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, if (large) Typeface.BOLD else Typeface.NORMAL)
            textSize = (if (large) (if ((meaning?.length ?: 0) < 50) 30f else 25f) else if (longText) 13.5f else 16f) * u; color = CREAM
        }
        val refPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textSize = 12.5f * u; letterSpacing = 0.06f; color = GOLD_TEXT
        }
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 8.5f * u; letterSpacing = 0.3f; color = GOLD_TEXT; alpha = 190
        }
        val hl = layout(heading.uppercase(), headingPaint, 0f)
        val al = arabic?.let { layout(it, arabicPaint, 10 * u, rtl = true) }
        val ml = meaning?.let { layout(it, meaningPaint, (if (large) 7f else 4f) * u) }
        val rl = layout(reference, refPaint, 0f)
        val bl = layout("QURAN FOR WOMEN", brandPaint, 0f)
        val gap = 18 * u
        val top = tileTopInset(w)
        val content: Float = hl.height + (al?.let { gap + it.height } ?: 0f) + (ml?.let { gap + it.height } ?: 0f) + gap + 12 * u + gap * 0.7f + rl.height + 8 * u + bl.height
        val h = maxOf(w * 1.4f, top * 2 + content).toInt()

        val bmp = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        drawTileFrame(c, w, h.toFloat())
        var y: Float = top + ((h - top * 2) - content) / 2
        fun draw(l: StaticLayout) {
            c.save(); c.translate(side, y); l.draw(c); c.restore(); y += l.height
        }
        draw(hl)
        al?.let { y += gap; draw(it) }
        ml?.let { y += gap; draw(it) }
        y += gap
        // A small gold divider.
        val g = goldShader(0f, 0f, w, 40 * u)
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = g; strokeWidth = 0.9f * u }
        val cy = y + 6 * u
        c.drawLine(w / 2 - 60 * u, cy, w / 2 - 12 * u, cy, lp)
        c.drawLine(w / 2 + 12 * u, cy, w / 2 + 60 * u, cy, lp)
        c.drawPath(star(w / 2, cy, 6 * u), Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = g })
        y += 12 * u + gap * 0.7f
        draw(rl); y += 8 * u
        draw(bl)
        return bmp
    }

    // Mosque card

    /**
     * A white card with a gold leaf band and a black skyline, as a picture.
     * [arabicBody] is drawn right to left in the Quran font; otherwise [body] in a serif.
     */
    fun renderMosqueCard(
        context: Context,
        bandTitle: String,
        bandIsArabic: Boolean,
        subtitle: String,
        body: String,
        bodyIsArabic: Boolean,
        footnote: String?,
        width: Int = 1080,
        rounded: Boolean = true,
    ): Bitmap {
        val w = width.toFloat()
        val u = w / 400f
        val side = 34 * u
        val textW = (w - 2 * side).toInt()
        val bandTop = 34 * u
        val bandH = 46 * u
        val textTop = bandTop + bandH + 52 * u
        val skyline = 118 * u
        val minH = w * 1.4f

        fun layout(text: String, paint: TextPaint, spacing: Float, rtl: Boolean) =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, textW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR)
                .setLineSpacing(spacing, 1f)
                .setIncludePad(true)
                .build()

        val arabicFace = arabicTypeface(context)
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (bodyIsArabic) arabicFace else Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            color = INK
        }
        val footPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textSize = 11.5f * u; letterSpacing = 0.05f; color = GOLD_INK
        }
        val footLayout = footnote?.let { layout(it, footPaint, 0f, false) }
        // Largest size that fits the card; long surahs make the card taller instead of tiny.
        val room = minH - textTop - skyline - 24 * u - (footLayout?.let { it.height + 14 * u } ?: 0f)
        var size = if (bodyIsArabic) (if (body.length < 90) 36f else 28f) else (if (body.length < 120) 20f else 17f)
        val minSize = if (bodyIsArabic) 17f else 13f
        var bodyLayout: StaticLayout
        while (true) {
            bodyPaint.textSize = size * u
            bodyLayout = layout(body, bodyPaint, (if (bodyIsArabic) 9f else 4f) * u, bodyIsArabic)
            val fitsWidth = (0 until bodyLayout.lineCount).all { bodyLayout.getLineWidth(it) <= textW + 1 }
            if ((bodyLayout.height <= room && fitsWidth) || size <= minSize) break
            size -= 1f
        }
        val needed = textTop + bodyLayout.height + (footLayout?.let { it.height + 14 * u } ?: 0f) + 24 * u + skyline
        val h = maxOf(minH, needed)
        val hi = h.toInt()

        val bmp = Bitmap.createBitmap(width, hi, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val radius = if (rounded) 20 * u else 0f
        val clip = Path().apply { addRoundRect(RectF(0f, 0f, w, h), radius, radius, Path.Direction.CW) }
        c.save()
        c.clipPath(clip)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h, 0xFFFFFFFF.toInt(), 0xFFF5F1E9.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        // Faint lattice, like a watermark.
        val wm = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF9C8F78.toInt(); strokeWidth = 0.7f * u; alpha = 16 }
        for (s in Arabesque.lattice(w, h, 38 * u, 19 * u, 19 * u)) c.drawLine(s[0], s[1], s[2], s[3], wm)

        // Gold leaf band.
        p.shader = LinearGradient(0f, bandTop, 0f, bandTop + bandH,
            intArrayOf(0xFF9C7A34.toInt(), 0xFFF6E7BC.toInt(), 0xFFD2AD5B.toInt(), 0xFFB08A3E.toInt(), 0xFFE9CF8F.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, bandTop, w, bandTop + bandH, p)
        p.shader = goldShader(0f, 0f, w, 30 * u)
        p.alpha = 90
        c.drawRect(0f, bandTop, w, bandTop + bandH, p)
        p.alpha = 255
        p.shader = null
        p.color = 0xFF7A5C22.toInt()
        c.drawRect(0f, bandTop - 1.6f * u, w, bandTop, p)
        c.drawRect(0f, bandTop + bandH, w, bandTop + bandH + 1.6f * u, p)
        val bandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (bandIsArabic) arabicFace else Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = (if (bandIsArabic) 27f else 17f) * u
            color = 0xFF2A1F0C.toInt()
            textAlign = Paint.Align.CENTER
            if (!bandIsArabic) letterSpacing = 0.08f
        }
        // Centre the ink itself; the Quran font carries tall marks above and below its letters.
        val ink = android.graphics.Rect()
        bandPaint.getTextBounds(bandTitle, 0, bandTitle.length, ink)
        c.drawText(bandTitle, w / 2, bandTop + bandH / 2 - ink.exactCenterY(), bandPaint)
        // Subtitle under the band.
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textSize = 11f * u; letterSpacing = 0.22f; color = GOLD_INK; textAlign = Paint.Align.CENTER
        }
        c.drawText(subtitle.uppercase(), w / 2, bandTop + bandH + 26 * u, subPaint)

        // Body, centred in the space between band and skyline.
        val areaTop = textTop
        val areaBottom = h - skyline - 24 * u
        val block = bodyLayout.height + (footLayout?.let { it.height + 14 * u } ?: 0f)
        var y = areaTop + ((areaBottom - areaTop) - block).coerceAtLeast(0f) / 2
        c.save(); c.translate(side, y); bodyLayout.draw(c); c.restore()
        y += bodyLayout.height
        footLayout?.let { y += 14 * u; c.save(); c.translate(side, y); it.draw(c); c.restore() }

        drawSkyline(c, w, h, u)
        val brand = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 7.5f * u; letterSpacing = 0.34f
            color = 0xFFE9CF8F.toInt(); textAlign = Paint.Align.CENTER
        }
        c.drawText("QURAN FOR WOMEN", w / 2, h - 8 * u, brand)
        c.restore()
        return bmp
    }

    /** Domes and minarets in black along the foot of the card. */
    private fun drawSkyline(c: Canvas, w: Float, h: Float, u: Float) {
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF121212.toInt() }
        val ground = h - 22 * u
        c.drawRect(0f, ground, w, h, ink)
        val cx = w / 2

        fun dome(x: Float, base: Float, r: Float, finial: Boolean) {
            // Onion dome: a drum, then a bulb that narrows to a point.
            val path = Path().apply {
                moveTo(x - r, base)
                cubicTo(x - r * 1.15f, base - r * 0.9f, x - r * 0.35f, base - r * 1.35f, x, base - r * 1.75f)
                cubicTo(x + r * 0.35f, base - r * 1.35f, x + r * 1.15f, base - r * 0.9f, x + r, base)
                close()
            }
            c.drawPath(path, ink)
            if (finial) {
                c.drawRect(x - 0.9f * u, base - r * 1.75f - 9 * u, x + 0.9f * u, base - r * 1.75f, ink)
                // Crescent.
                val cy = base - r * 1.75f - 12 * u
                c.drawCircle(x, cy, 4.2f * u, ink)
                c.drawCircle(x + 2f * u, cy - 1f * u, 3.6f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFAF8F3.toInt() })
            }
        }

        fun minaret(x: Float, height: Float, width: Float) {
            val top = ground - height
            c.drawRect(x - width / 2, top, x + width / 2, ground, ink)
            // Two balconies.
            for (f in listOf(0.38f, 0.72f)) {
                val by = ground - height * f
                c.drawRect(x - width * 0.9f, by - 2.2f * u, x + width * 0.9f, by + 1.2f * u, ink)
            }
            // Pointed cap.
            val cap = Path().apply {
                moveTo(x - width * 0.75f, top)
                quadTo(x - width * 0.6f, top - width * 1.2f, x, top - width * 2.6f)
                quadTo(x + width * 0.6f, top - width * 1.2f, x + width * 0.75f, top)
                close()
            }
            c.drawPath(cap, ink)
            c.drawRect(x - 0.7f * u, top - width * 2.6f - 6 * u, x + 0.7f * u, top - width * 2.6f, ink)
        }

        // Far minarets, low halls, side domes, near minarets, then the great dome.
        minaret(cx - 168 * u, 62 * u, 6.5f * u)
        minaret(cx + 168 * u, 62 * u, 6.5f * u)
        c.drawRect(cx - 200 * u, ground - 16 * u, cx + 200 * u, ground, ink)
        dome(cx - 128 * u, ground - 16 * u, 15 * u, finial = false)
        dome(cx + 128 * u, ground - 16 * u, 15 * u, finial = false)
        c.drawRect(cx - 100 * u, ground - 30 * u, cx + 100 * u, ground, ink)
        minaret(cx - 88 * u, 86 * u, 8.5f * u)
        minaret(cx + 88 * u, 86 * u, 8.5f * u)
        dome(cx - 50 * u, ground - 30 * u, 14 * u, finial = false)
        dome(cx + 50 * u, ground - 30 * u, 14 * u, finial = false)
        c.drawRect(cx - 34 * u, ground - 44 * u, cx + 34 * u, ground, ink)
        dome(cx, ground - 44 * u, 30 * u, finial = true)
        // Arched windows in the hall.
        val window = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFAF8F3.toInt(); alpha = 230 }
        for (k in -2..2) {
            val x = cx + k * 13 * u
            val top = ground - 22 * u
            val arch = Path().apply {
                moveTo(x - 3.2f * u, ground - 6 * u)
                lineTo(x - 3.2f * u, top + 4 * u)
                quadTo(x - 3.2f * u, top, x, top - 2.5f * u)
                quadTo(x + 3.2f * u, top, x + 3.2f * u, top + 4 * u)
                lineTo(x + 3.2f * u, ground - 6 * u)
                close()
            }
            c.drawPath(arch, window)
        }
    }

    // Names card

    /**
     * A navy panel with an arched top on an embossed gold ground, as for the 99 Names.
     * Front: [big] (a Name in large Arabic), [title], [subtitle]. Back: [bodyArabic] and [body].
     */
    fun renderNameCard(
        context: Context,
        big: String?,
        title: String,
        subtitle: String?,
        bodyArabic: String?,
        body: String?,
        footnote: String?,
        number: Int?,
        width: Int = 1080,
    ): Bitmap {
        val w = width.toFloat()
        val u = w / 400f
        val m = 26 * u
        val left = m
        val right = w - m
        val textW = (right - left - 40 * u).toInt()
        fun layout(text: String, paint: TextPaint, spacing: Float, rtl: Boolean = false) =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, textW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR)
                .setLineSpacing(spacing, 1f).setIncludePad(true).build()
        val goldText = 0xFFE6C77E.toInt()
        val cream = 0xFFF7EEDC.toInt()
        val blocks = ArrayList<Pair<StaticLayout, Float>>() // layout and gap before it
        big?.let {
            val bp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = arabicTypeface(context); color = goldText; textSize = 74 * u }
            while (bp.measureText(it) > textW && bp.textSize > 30 * u) bp.textSize -= 2 * u
            blocks += layout(it, bp, 0f, rtl = true) to 0f
        }
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); color = goldText; textSize = (if (big != null) 27f else 22f) * u }
        blocks += layout(title, tp, 0f) to (if (big != null) 18 * u else 0f)
        subtitle?.let {
            val sp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); color = cream; textSize = 18 * u }
            blocks += layout(it, sp, 3 * u) to 12 * u
        }
        bodyArabic?.let {
            val ap = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = arabicTypeface(context); color = goldText; textSize = 21 * u }
            blocks += layout(it, ap, 8 * u, rtl = true) to 16 * u
        }
        body?.let {
            val bp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL); color = cream; textSize = 14.5f * u }
            blocks += layout(it, bp, 4 * u) to 14 * u
        }
        footnote?.let {
            val fp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); color = goldText; textSize = 11.5f * u }
            blocks += layout(it, fp, 0f) to 12 * u
        }
        val total = blocks.sumOf { (l, g) -> (l.height + g).toDouble() }.toFloat()
        val archBaseForSize = m + 78 * u
        val h = maxOf(w * 1.42f, archBaseForSize + 6 * u + total + (if (number != null) 50 * u else 24 * u) + m + 24 * u)
        val bmp = Bitmap.createBitmap(width, h.toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val clip = Path().apply { addRoundRect(RectF(0f, 0f, w, h), 22 * u, 22 * u, Path.Direction.CW) }
        c.save(); c.clipPath(clip)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w, h, intArrayOf(0xFFF1E4BC.toInt(), 0xFFDCC48A.toInt(), 0xFFEBDAAA.toInt(), 0xFFD2B676.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        // Embossed lattice: a light edge and a dark edge offset from each other.
        val cell = 30 * u
        val segs = Arabesque.lattice(w, h, cell, cell / 2, cell / 2)
        val light = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); alpha = 120; strokeWidth = 1.1f * u; strokeCap = Paint.Cap.ROUND }
        val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF7A5C22.toInt(); alpha = 90; strokeWidth = 1.1f * u; strokeCap = Paint.Cap.ROUND }
        val o = 0.8f * u
        for (sg in segs) c.drawLine(sg[0] - o, sg[1] - o, sg[2] - o, sg[3] - o, light)
        for (sg in segs) c.drawLine(sg[0] + o, sg[1] + o, sg[2] + o, sg[3] + o, dark)

        // The arched navy panel.
        val archTop = m
        val archBase = archBaseForSize
        val bottom = h - m
        val r = 18 * u
        val panel = Path().apply {
            moveTo(left, archBase)
            cubicTo(left, archBase - 34 * u, w / 2 - 70 * u, archBase - 20 * u, w / 2 - 30 * u, archTop + 26 * u)
            quadTo(w / 2 - 8 * u, archTop + 8 * u, w / 2, archTop)
            quadTo(w / 2 + 8 * u, archTop + 8 * u, w / 2 + 30 * u, archTop + 26 * u)
            cubicTo(w / 2 + 70 * u, archBase - 20 * u, right, archBase - 34 * u, right, archBase)
            lineTo(right, bottom - r)
            quadTo(right, bottom, right - r, bottom)
            lineTo(left + r, bottom)
            quadTo(left, bottom, left, bottom - r)
            close()
        }
        p.shader = LinearGradient(0f, archTop, 0f, bottom, 0xFF22305E.toInt(), 0xFF141B3A.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(panel, p)
        p.shader = null
        c.drawPath(panel, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = goldShader(0f, 0f, w, 60 * u); style = Paint.Style.STROKE; strokeWidth = 2f * u })

        val areaTop = archBase + 6 * u
        val areaBottom = bottom - (if (number != null) 50 * u else 24 * u)
        var y = areaTop + ((areaBottom - areaTop) - total).coerceAtLeast(0f) / 2
        for ((l, g) in blocks) {
            y += g
            c.save(); c.translate(left + 20 * u, y); l.draw(c); c.restore()
            y += l.height
        }
        number?.let { n ->
            val cy = bottom - 26 * u
            c.drawPath(star(w / 2, cy, 13 * u, inner = 0.72f), Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = goldShader(w / 2 - 13 * u, cy - 13 * u, w / 2 + 13 * u, cy + 13 * u) })
            val np = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); color = 0xFF141B3A.toInt(); textSize = 11 * u; textAlign = Paint.Align.CENTER }
            val ink = android.graphics.Rect(); np.getTextBounds("$n", 0, "$n".length, ink)
            c.drawText("$n", w / 2, cy - ink.exactCenterY(), np)
        }
        c.restore()
        return bmp
    }

    /** The card on a soft paper ground with a gentle shadow, ready to post. */
    fun onPaper(card: Bitmap, background: Int = 0xFFEFEAE1.toInt()): Bitmap {
        val margin = (card.width * 0.08f).toInt()
        val out = Bitmap.createBitmap(card.width + margin * 2, card.height + margin * 2, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(background)
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = background
            setShadowLayer(card.width * 0.03f, 0f, card.width * 0.012f, 0x40000000)
        }
        val r = card.width * 0.05f
        c.drawRoundRect(RectF(margin.toFloat(), margin.toFloat(), (margin + card.width).toFloat(), (margin + card.height).toFloat()), r, r, shadow)
        c.drawBitmap(card, margin.toFloat(), margin.toFloat(), null)
        return out
    }

    /** Writes a card picture into the share folder. Run off the main thread. */
    fun writeShareFile(context: Context, bitmap: Bitmap, name: String): java.io.File {
        val file = context.sharedCacheFile("$name.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    /** Saves a card picture to Photos. Returns false where the phone needs the share sheet instead. */
    fun saveToPhotos(context: Context, bitmap: Bitmap, name: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$name-${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Quran for Women")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = runCatching { resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) }.getOrNull() ?: return false
        val written = runCatching {
            resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
        }.getOrDefault(false)
        if (!written) {
            runCatching { resolver.delete(uri, null, null) }
            return false
        }
        values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
        runCatching { resolver.update(uri, values, null, null) }
        return true
    }
}
