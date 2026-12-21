package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import com.example.model.CaptionClip
import com.example.model.OverlayLayer
import com.example.model.OverlayType
import com.example.model.StudioFont
import java.io.File

/**
 * Renders Text and Image overlays to ARGB Bitmaps at export resolution so
 * Media3 BitmapOverlay reproduces custom fonts, strokes, pill backgrounds,
 * and rounded photo overlays accurately in the exported MP4.
 */
object OverlayBitmapRenderer {

    fun createTransparentPlaceholder(): Bitmap =
        Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)

    suspend fun renderOverlayBitmapWithCutout(
        context: Context,
        overlay: OverlayLayer,
        exportWidth: Int,
        exportHeight: Int,
        availableFonts: List<StudioFont>
    ): Bitmap {
        var bmp = renderOverlayBitmap(context, overlay, exportWidth, exportHeight, availableFonts)
        if (overlay.type == OverlayType.IMAGE && overlay.aiCutout.enabled) {
            val cutout = SelfieCutoutEngine.applyCutoutToBitmap(context, bmp, overlay.aiCutout)
            if (cutout !== bmp) bmp.recycle()
            bmp = cutout
        }
        return bmp
    }

    fun renderOverlayBitmap(
        context: Context,
        overlay: OverlayLayer,
        exportWidth: Int,
        exportHeight: Int,
        availableFonts: List<StudioFont>
    ): Bitmap {
        val raw = when (overlay.type) {
            OverlayType.TEXT -> renderTextBitmap(
                context = context,
                overlay = overlay,
                exportWidth = exportWidth,
                availableFonts = availableFonts
            )
            OverlayType.IMAGE -> renderImageBitmap(context, overlay, exportWidth, exportHeight)
            OverlayType.VIDEO -> createTransparentPlaceholder()
        }
        if (overlay.mask.isActive && overlay.type != OverlayType.VIDEO) {
            val masked = MaskGeometryEvaluator.applyMaskToBitmap(raw, overlay.mask, timeOffsetMs = 0L)
            if (masked !== raw) raw.recycle()
            return masked
        }
        return raw
    }

    /**
     * Renders a styled karaoke [CaptionClip] bitmap at export resolution, highlighting
     * [activeWordIndex] (or rendering cleanly with uniform color when < 0).
     */
    fun renderCaptionBitmap(
        context: Context,
        caption: CaptionClip,
        exportWidth: Int,
        availableFonts: List<StudioFont>,
        activeWordIndex: Int = -1
    ): Bitmap {
        val text = caption.text.trim().ifBlank { " " }
        val typeface = FontResolver.resolveTypeface(context, caption.fontId, availableFonts)
        val clampedSp = caption.fontSizeSp.coerceIn(
            com.example.model.CAPTION_FONT_SIZE_MIN_SP,
            com.example.model.CAPTION_FONT_SIZE_MAX_SP
        )
        val pixelScale = (exportWidth / 360f).coerceAtLeast(1.5f)
        val textSizePx = clampedSp * pixelScale
        val sizeFactor = (clampedSp / 24f).coerceIn(0.32f, 2.6f)

        val normalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSizePx
            color = caption.textColorArgb.toInt()
            textAlign = Paint.Align.LEFT
        }
        val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSizePx * 1.07f
            color = caption.highlightColorArgb.toInt()
            textAlign = Paint.Align.LEFT
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSizePx
            color = caption.strokeColorArgb.toInt()
            style = Paint.Style.STROKE
            strokeWidth = (caption.strokeWidthDp * sizeFactor * pixelScale).coerceAtLeast(1.2f)
            strokeJoin = Paint.Join.ROUND
            textAlign = Paint.Align.LEFT
        }

        // Wrap words into lines that stay safely inside 86% of export width
        val maxContentW = (exportWidth * 0.84f).coerceAtLeast(240f)
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val spaceW = normalPaint.measureText(" ")
        val lines = mutableListOf<List<Pair<Int, String>>>()
        var currentLine = mutableListOf<Pair<Int, String>>()
        var currentLineW = 0f

        words.forEachIndexed { idx, w ->
            val wWidth = normalPaint.measureText(w)
            if (currentLine.isNotEmpty() && currentLineW + spaceW + wWidth > maxContentW) {
                lines.add(currentLine)
                currentLine = mutableListOf()
                currentLineW = 0f
            }
            currentLine.add(idx to w)
            currentLineW += if (currentLine.size == 1) wWidth else (spaceW + wWidth)
        }
        if (currentLine.isNotEmpty()) lines.add(currentLine)
        if (lines.isEmpty()) lines.add(listOf(0 to " "))

        val fm = highlightPaint.fontMetrics
        val lineHeight = (fm.descent - fm.ascent) * 1.18f
        val measuredLineWidths = lines.map { line ->
            line.foldIndexed(0f) { i, acc, (wordIdx, word) ->
                val p = if (wordIdx == activeWordIndex) highlightPaint else normalPaint
                acc + p.measureText(word) + if (i > 0) spaceW else 0f
            }
        }
        val maxLineW = measuredLineWidths.maxOrNull() ?: textSizePx
        val padH = (14f * sizeFactor * pixelScale).toInt().coerceAtLeast(8)
        val padV = (9f * sizeFactor * pixelScale).toInt().coerceAtLeast(5)
        val bmpW = (maxLineW + padH * 2).toInt().coerceIn(24, (exportWidth * 0.96f).toInt().coerceAtLeast(64))
        val bmpH = (lineHeight * lines.size + padV * 2).toInt().coerceIn(20, (exportWidth * 1.4f).toInt().coerceAtLeast(64))

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (caption.hasBackgroundPill) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = caption.backgroundPillArgb.toInt()
                style = Paint.Style.FILL
            }
            val radius = (11f * sizeFactor * pixelScale).coerceIn(4f, 36f)
            canvas.drawRoundRect(RectF(0f, 0f, bmpW.toFloat(), bmpH.toFloat()), radius, radius, bgPaint)
        }

        var baselineY = padV - fm.ascent
        lines.forEachIndexed { lineIdx, lineWords ->
            val lineW = measuredLineWidths[lineIdx]
            var cursorX = (bmpW - lineW) / 2f
            lineWords.forEachIndexed { i, (wordIdx, word) ->
                if (i > 0) cursorX += spaceW
                val isActive = wordIdx == activeWordIndex
                val fillP = if (isActive) highlightPaint else normalPaint
                if (caption.strokeWidthDp > 0.2f) {
                    strokePaint.textSize = fillP.textSize
                    canvas.drawText(word, cursorX, baselineY, strokePaint)
                }
                canvas.drawText(word, cursorX, baselineY, fillP)
                cursorX += fillP.measureText(word)
            }
            baselineY += lineHeight
        }
        return bitmap
    }

    fun renderTextBitmap(
        context: Context,
        overlay: OverlayLayer,
        exportWidth: Int,
        availableFonts: List<StudioFont>,
        textOverride: String? = null,
        letterSpacingSp: Float = 0f
    ): Bitmap {
        val rawText = (textOverride ?: overlay.text).ifBlank { " " }
        val text = if (overlay.isUppercase) rawText.uppercase() else rawText
        val rawSub = overlay.subtitle.trim()
        val subtitleText = if (rawSub.isNotEmpty() && overlay.isUppercase) rawSub.uppercase() else rawSub

        val baseTypeface = FontResolver.resolveTypeface(context, overlay.fontId, availableFonts)
        val styleInt = when {
            overlay.isBold && overlay.isItalic -> android.graphics.Typeface.BOLD_ITALIC
            overlay.isBold -> android.graphics.Typeface.BOLD
            overlay.isItalic -> android.graphics.Typeface.ITALIC
            else -> android.graphics.Typeface.NORMAL
        }
        val styledTypeface = if (styleInt != android.graphics.Typeface.NORMAL) {
            android.graphics.Typeface.create(baseTypeface, styleInt)
        } else {
            baseTypeface
        }

        val paintAlign = when (overlay.textAlignment) {
            0 -> Paint.Align.LEFT
            2 -> Paint.Align.RIGHT
            else -> Paint.Align.CENTER
        }

        // Scale text size relative to a 360dp reference stage width
        val pixelScale = (exportWidth / 360f).coerceAtLeast(1.5f)
        val textSizePx = overlay.fontSizeSp * pixelScale
        val totalLetterSpacingSp = overlay.letterSpacingSp + letterSpacingSp
        val letterSpacingEm = if (overlay.fontSizeSp > 0f) {
            (totalLetterSpacingSp / overlay.fontSizeSp).coerceIn(-0.08f, 0.85f)
        } else 0f
        val strokePx = (overlay.strokeWidthPx.coerceIn(1f, 20f) * pixelScale * 0.55f).coerceAtLeast(2f)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = styledTypeface
            textSize = textSizePx
            letterSpacing = letterSpacingEm
            color = overlay.textColorArgb.toInt()
            textAlign = paintAlign
            if (overlay.hasDropShadow) {
                setShadowLayer(
                    (textSizePx * 0.14f).coerceAtLeast(4f),
                    0f,
                    (textSizePx * 0.08f).coerceAtLeast(2f),
                    0xCC000000.toInt()
                )
            }
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = styledTypeface
            textSize = textSizePx
            letterSpacing = letterSpacingEm
            color = overlay.strokeColorArgb.toInt()
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            strokeJoin = Paint.Join.ROUND
            textAlign = paintAlign
        }

        val subSizePx = (textSizePx * 0.56f).coerceAtLeast(16f)
        val subFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface
            textSize = subSizePx
            letterSpacing = (letterSpacingEm * 0.7f).coerceIn(-0.05f, 0.6f)
            val baseColor = overlay.textColorArgb.toInt()
            val subAlpha = ((android.graphics.Color.alpha(baseColor)) * 0.88f).toInt().coerceIn(0, 255)
            color = android.graphics.Color.argb(
                subAlpha,
                android.graphics.Color.red(baseColor),
                android.graphics.Color.green(baseColor),
                android.graphics.Color.blue(baseColor)
            )
            textAlign = paintAlign
            if (overlay.hasDropShadow) {
                setShadowLayer(
                    (subSizePx * 0.14f).coerceAtLeast(3f),
                    0f,
                    (subSizePx * 0.08f).coerceAtLeast(2f),
                    0xCC000000.toInt()
                )
            }
        }
        val subStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface
            textSize = subSizePx
            letterSpacing = (letterSpacingEm * 0.7f).coerceIn(-0.05f, 0.6f)
            color = overlay.strokeColorArgb.toInt()
            style = Paint.Style.STROKE
            strokeWidth = (strokePx * 0.65f).coerceAtLeast(1.5f)
            strokeJoin = Paint.Join.ROUND
            textAlign = paintAlign
        }

        val lines = text.split("\n")
        val fm = fillPaint.fontMetrics
        val lineHeight = (fm.descent - fm.ascent) * 1.15f
        val maxMainWidth = lines.maxOfOrNull { line ->
            val bounds = Rect()
            fillPaint.getTextBounds(line, 0, line.length, bounds)
            maxOf(bounds.width().toFloat(), fillPaint.measureText(line))
        } ?: textSizePx

        val subLines = if (subtitleText.isNotEmpty()) subtitleText.split("\n") else emptyList()
        val subFm = subFillPaint.fontMetrics
        val subLineHeight = (subFm.descent - subFm.ascent) * 1.18f
        val maxSubWidth = subLines.maxOfOrNull { line ->
            val bounds = Rect()
            subFillPaint.getTextBounds(line, 0, line.length, bounds)
            maxOf(bounds.width().toFloat(), subFillPaint.measureText(line))
        } ?: 0f

        val subGapPx = if (subLines.isNotEmpty()) (6f * pixelScale) else 0f
        val contentWidth = maxOf(maxMainWidth, maxSubWidth)
        val contentHeight = (lineHeight * lines.size) + subGapPx + (subLineHeight * subLines.size)

        val padH = (24f * pixelScale + strokePx).toInt()
        val padV = (16f * pixelScale + strokePx * 0.5f).toInt()
        val bmpW = (contentWidth + padH * 2).toInt().coerceIn(32, exportWidth * 2)
        val bmpH = (contentHeight + padV * 2).toInt().coerceIn(32, exportWidth * 2)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (overlay.hasBackground) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = overlay.backgroundColorArgb.toInt()
                style = Paint.Style.FILL
            }
            val radius = overlay.cornerRadiusDp.coerceIn(0f, 36f) * pixelScale
            canvas.drawRoundRect(RectF(0f, 0f, bmpW.toFloat(), bmpH.toFloat()), radius, radius, bgPaint)
        }

        val drawX = when (overlay.textAlignment) {
            0 -> padH.toFloat()
            2 -> (bmpW - padH).toFloat()
            else -> bmpW / 2f
        }
        var baselineY = padV - fm.ascent
        for (line in lines) {
            if (overlay.hasStroke) {
                canvas.drawText(line, drawX, baselineY, strokePaint)
            }
            canvas.drawText(line, drawX, baselineY, fillPaint)
            baselineY += lineHeight
        }

        if (subLines.isNotEmpty()) {
            var subBaselineY = padV + (lineHeight * lines.size) + subGapPx - subFm.ascent
            for (sLine in subLines) {
                if (overlay.hasStroke) {
                    canvas.drawText(sLine, drawX, subBaselineY, subStrokePaint)
                }
                canvas.drawText(sLine, drawX, subBaselineY, subFillPaint)
                subBaselineY += subLineHeight
            }
        }
        return bitmap
    }

    private fun renderImageBitmap(
        context: Context,
        overlay: OverlayLayer,
        exportWidth: Int,
        exportHeight: Int
    ): Bitmap {
        val uriStr = overlay.imageUri ?: return createTransparentPlaceholder()
        val uri = Uri.parse(uriStr)

        val source = runCatching {
            val input = if (uri.scheme == "file" && uri.path != null) {
                File(uri.path!!).inputStream()
            } else {
                context.contentResolver.openInputStream(uri)
            }
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            input?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull() ?: return createTransparentPlaceholder()

        val croppedSource = if (overlay.crop.isActive) {
            val cLeft = (source.width * overlay.crop.left.coerceIn(0f, 0.45f)).toInt()
            val cTop = (source.height * overlay.crop.top.coerceIn(0f, 0.45f)).toInt()
            val cRight = (source.width * overlay.crop.right.coerceIn(0f, 0.45f)).toInt()
            val cBottom = (source.height * overlay.crop.bottom.coerceIn(0f, 0.45f)).toInt()
            val cW = (source.width - cLeft - cRight).coerceAtLeast(16)
            val cH = (source.height - cTop - cBottom).coerceAtLeast(16)
            val sub = Bitmap.createBitmap(source, cLeft, cTop, cW, cH)
            if (sub !== source) source.recycle()
            sub
        } else {
            source
        }

        val maxSide = (minOf(exportWidth, exportHeight) * if (overlay.fullFrameFill) 0.96f else 0.48f)
            .toInt()
            .coerceAtLeast(200)
        val ratio = croppedSource.width.toFloat() / croppedSource.height.coerceAtLeast(1).toFloat()
        val targetW: Int
        val targetH: Int
        if (ratio >= 1f) {
            targetW = maxSide
            targetH = (maxSide / ratio).toInt().coerceAtLeast(32)
        } else {
            targetH = maxSide
            targetW = (maxSide * ratio).toInt().coerceAtLeast(32)
        }

        val scaled = Bitmap.createScaledBitmap(croppedSource, targetW, targetH, true)
        if (scaled !== croppedSource) croppedSource.recycle()

        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val pixelScale = (exportWidth / 360f).coerceAtLeast(1.5f)
        if (overlay.cornerRadiusDp > 0.5f) {
            val cornerPx = overlay.cornerRadiusDp * pixelScale
            val rect = RectF(0f, 0f, targetW.toFloat(), targetH.toFloat())
            val clipPath = Path().apply { addRoundRect(rect, cornerPx, cornerPx, Path.Direction.CW) }
            canvas.clipPath(clipPath)
        }
        if (overlay.flipHorizontal || overlay.flipVertical) {
            canvas.scale(
                if (overlay.flipHorizontal) -1f else 1f,
                if (overlay.flipVertical) -1f else 1f,
                targetW / 2f,
                targetH / 2f
            )
        }
        canvas.drawBitmap(scaled, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        scaled.recycle()
        return out
    }
}
