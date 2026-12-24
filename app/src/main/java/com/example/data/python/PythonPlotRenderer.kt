package com.example.data.python

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object PythonPlotRenderer {

    private val DARK_PALETTE = intArrayOf(
        0xFF38BDF8.toInt(), // CyanGlow
        0xFFFACC15.toInt(), // GoldCoin
        0xFF34D399.toInt(), // GeometryEmerald
        0xFFA78BFA.toInt(), // Violet
        0xFFFB7185.toInt(), // Coral Rose
        0xFFFB923C.toInt(), // Orange
        0xFF60A5FA.toInt(), // Sky Blue
        0xFFE879F9.toInt()  // Magenta
    )

    private val LIGHT_PALETTE = intArrayOf(
        0xFF1F77B4.toInt(),
        0xFFFF7F0E.toInt(),
        0xFF2CA02C.toInt(),
        0xFFD62728.toInt(),
        0xFF9467BD.toInt(),
        0xFF8C564B.toInt(),
        0xFFE377C2.toInt(),
        0xFF17BECF.toInt()
    )

    fun resolveColor(spec: String?, paletteIdx: Int, isDarkBg: Boolean, defaultFallback: Int? = null): Int {
        val raw = spec?.trim()?.lowercase().orEmpty()
        if (raw.isEmpty() || raw == "none" || raw == "null") {
            if (defaultFallback != null) return defaultFallback
            val pal = if (isDarkBg) DARK_PALETTE else LIGHT_PALETTE
            return pal[Math.floorMod(paletteIdx, pal.size)]
        }

        if (raw.startsWith("#")) {
            val hex = raw.removePrefix("#")
            try {
                return when (hex.length) {
                    3 -> {
                        val r = "${hex[0]}${hex[0]}".toInt(16)
                        val g = "${hex[1]}${hex[1]}".toInt(16)
                        val b = "${hex[2]}${hex[2]}".toInt(16)
                        (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    6 -> (0xFF000000 or hex.toLong(16)).toInt()
                    8 -> {
                        // Matplotlib uses #RRGGBBAA; Android uses #AARRGGBB
                        val rrggbb = hex.substring(0, 6).toLong(16)
                        val aa = hex.substring(6, 8).toLong(16)
                        ((aa shl 24) or rrggbb).toInt()
                    }
                    else -> DARK_PALETTE[0]
                }
            } catch (_: Exception) {
            }
        }

        return when (raw) {
            "b", "blue" -> if (isDarkBg) 0xFF60A5FA.toInt() else 0xFF2563EB.toInt()
            "darkblue", "navy" -> if (isDarkBg) 0xFF3B82F6.toInt() else 0xFF1E3A8A.toInt()
            "skyblue", "lightblue", "deepskyblue" -> 0xFF38BDF8.toInt()
            "c", "cyan", "aqua" -> 0xFF22D3EE.toInt()
            "teal" -> 0xFF2DD4BF.toInt()
            "g", "green", "limegreen" -> if (isDarkBg) 0xFF34D399.toInt() else 0xFF16A34A.toInt()
            "darkgreen", "forestgreen" -> 0xFF10B981.toInt()
            "lime" -> 0xFF84CC16.toInt()
            "r", "red" -> if (isDarkBg) 0xFFF87171.toInt() else 0xFFDC2626.toInt()
            "crimson", "firebrick", "darkred" -> 0xFFEF4444.toInt()
            "coral", "salmon", "tomato" -> 0xFFFB7185.toInt()
            "y", "yellow", "gold" -> 0xFFFACC15.toInt()
            "orange", "darkorange" -> 0xFFFB923C.toInt()
            "m", "magenta", "fuchsia" -> 0xFFE879F9.toInt()
            "purple", "violet", "indigo" -> 0xFFA78BFA.toInt()
            "pink", "hotpink" -> 0xFFF472B6.toInt()
            "brown", "saddlebrown", "sienna" -> 0xFFD97706.toInt()
            "k", "black" -> if (isDarkBg) 0xFFE2E8F0.toInt() else 0xFF0F172A.toInt()
            "w", "white" -> if (isDarkBg) 0xFFF8FAFC.toInt() else 0xFFFFFFFF.toInt()
            "gray", "grey" -> 0xFF94A3B8.toInt()
            "lightgray", "lightgrey", "silver" -> 0xFFCBD5E1.toInt()
            "darkgray", "darkgrey", "dimgray" -> 0xFF64748B.toInt()
            else -> {
                val pal = if (isDarkBg) DARK_PALETTE else LIGHT_PALETTE
                pal[Math.floorMod(paletteIdx, pal.size)]
            }
        }
    }

    private fun isTransparentColorSpec(spec: String?): Boolean {
        val raw = spec?.trim()?.lowercase().orEmpty()
        return raw == "none" || raw == "transparent"
    }

    private fun applyAlpha(color: Int, alpha: Float): Int {
        val baseA = (color ushr 24) and 0xFF
        val finalA = (baseA * alpha.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        return (color and 0x00FFFFFF) or (finalA shl 24)
    }

    private fun isDarkBackground(bgSpec: String?): Boolean {
        if (bgSpec.isNullOrBlank()) return true
        val raw = bgSpec.trim().lowercase()
        return when (raw) {
            "w", "white", "#fff", "#ffffff", "light", "ivory", "snow" -> false
            else -> {
                if (raw.startsWith("#") && raw.length >= 7) {
                    try {
                        val rgb = raw.substring(1, 7).toInt(16)
                        val r = (rgb shr 16) and 0xFF
                        val g = (rgb shr 8) and 0xFF
                        val b = rgb and 0xFF
                        val lum = (0.299 * r + 0.587 * g + 0.114 * b)
                        lum < 140.0
                    } catch (_: Exception) {
                        true
                    }
                } else {
                    true
                }
            }
        }
    }

    fun render(state: PlotCanvasState): Bitmap {
        val aspect = (state.figHeightInches / state.figWidthInches.coerceAtLeast(1.0)).coerceIn(0.48, 1.35)
        val widthPx = 1080
        val heightPx = (widthPx * aspect).roundToInt().coerceIn(540, 1320)

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val isDarkBg = isDarkBackground(state.facecolor)
        val bgColor = if (state.facecolor.isNullOrBlank()) {
            0xFF0B1220.toInt()
        } else {
            val rawBg = state.facecolor!!.trim().lowercase()
            if (rawBg == "w" || rawBg == "white") 0xFFFFFFFF.toInt()
            else resolveColor(state.facecolor, 0, isDarkBg = false, defaultFallback = 0xFF0B1220.toInt())
        }

        val textColor = if (isDarkBg) 0xFFE2E8F0.toInt() else 0xFF0F172A.toInt()
        val secondaryTextColor = if (isDarkBg) 0xFF94A3B8.toInt() else 0xFF475569.toInt()
        val gridColor = if (isDarkBg) 0xFF334155.toInt() else 0xFFCBD5E1.toInt()
        val axisColor = if (isDarkBg) 0xFF64748B.toInt() else 0xFF334155.toInt()

        canvas.drawColor(bgColor)

        val pieOnly = state.commands.isNotEmpty() && state.commands.all { it is PlotCommand.PieChart }

        val leftPad = if (pieOnly || state.axisOff) 44f else if (state.yLabel.isNotBlank()) 128f else 98f
        val rightPad = 48f
        val topPad = if (state.title.isNotBlank()) 88f else 44f
        val bottomPad = if (pieOnly || state.axisOff) 48f else if (state.xLabel.isNotBlank()) 110f else 74f

        val plotRect = RectF(
            leftPad,
            topPad,
            widthPx - rightPad,
            heightPx - bottomPad
        )

        // Title
        if (state.title.isNotBlank()) {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 30f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(state.title, widthPx / 2f, 50f, titlePaint)
        }

        if (pieOnly) {
            val pieCmd = state.commands.last() as PlotCommand.PieChart
            drawPieChart(canvas, plotRect, pieCmd, isDarkBg, textColor)
            return bitmap
        }

        // Compute data bounding box
        var dMinX = Double.POSITIVE_INFINITY
        var dMaxX = Double.NEGATIVE_INFINITY
        var dMinY = Double.POSITIVE_INFINITY
        var dMaxY = Double.NEGATIVE_INFINITY

        fun includePoint(px: Double, py: Double) {
            if (!px.isFinite() || !py.isFinite()) return
            if (px < dMinX) dMinX = px
            if (px > dMaxX) dMaxX = px
            if (py < dMinY) dMinY = py
            if (py > dMaxY) dMaxY = py
        }

        for (cmd in state.commands) {
            when (cmd) {
                is PlotCommand.LineSeries -> {
                    for (i in 0 until min(cmd.xs.size, cmd.ys.size)) includePoint(cmd.xs[i], cmd.ys[i])
                }
                is PlotCommand.ScatterSeries -> {
                    for (i in 0 until min(cmd.xs.size, cmd.ys.size)) includePoint(cmd.xs[i], cmd.ys[i])
                }
                is PlotCommand.BarSeries -> {
                    for (i in cmd.positions.indices) {
                        val p = cmd.positions[i]
                        val len = cmd.lengths[i]
                        val w = cmd.widths[i]
                        val base = cmd.baseOffsets[i]
                        if (cmd.horizontal) {
                            includePoint(base, p - w / 2.0)
                            includePoint(base + len, p + w / 2.0)
                        } else {
                            includePoint(p - w / 2.0, base)
                            includePoint(p + w / 2.0, base + len)
                        }
                    }
                }
                is PlotCommand.FillPolygon -> {
                    for (i in 0 until min(cmd.xs.size, cmd.ys.size)) includePoint(cmd.xs[i], cmd.ys[i])
                }
                is PlotCommand.CirclePatch -> {
                    includePoint(cmd.cx - cmd.radius, cmd.cy - cmd.radius)
                    includePoint(cmd.cx + cmd.radius, cmd.cy + cmd.radius)
                }
                is PlotCommand.RectPatch -> {
                    includePoint(cmd.x, cmd.y)
                    includePoint(cmd.x + cmd.width, cmd.y + cmd.height)
                }
                is PlotCommand.ArcPatch -> {
                    includePoint(cmd.cx - cmd.width / 2.0, cmd.cy - cmd.height / 2.0)
                    includePoint(cmd.cx + cmd.width / 2.0, cmd.cy + cmd.height / 2.0)
                }
                is PlotCommand.WedgePatch -> {
                    includePoint(cmd.cx - cmd.radius, cmd.cy - cmd.radius)
                    includePoint(cmd.cx + cmd.radius, cmd.cy + cmd.radius)
                }
                is PlotCommand.ArrowCommand -> {
                    includePoint(cmd.x1, cmd.y1)
                    includePoint(cmd.x2, cmd.y2)
                }
                is PlotCommand.TextLabel -> {
                    includePoint(cmd.x, cmd.y)
                }
                is PlotCommand.RefLine -> {
                    if (cmd.isHorizontal) {
                        if (cmd.position < dMinY) dMinY = cmd.position
                        if (cmd.position > dMaxY) dMaxY = cmd.position
                    } else {
                        if (cmd.position < dMinX) dMinX = cmd.position
                        if (cmd.position > dMaxX) dMaxX = cmd.position
                    }
                }
                is PlotCommand.PieChart -> Unit
            }
        }

        if (!dMinX.isFinite() || !dMaxX.isFinite()) {
            dMinX = -5.0
            dMaxX = 5.0
        }
        if (!dMinY.isFinite() || !dMaxY.isFinite()) {
            dMinY = -5.0
            dMaxY = 5.0
        }

        if (abs(dMaxX - dMinX) < 1e-9) {
            dMinX -= 1.0
            dMaxX += 1.0
        }
        if (abs(dMaxY - dMinY) < 1e-9) {
            dMinY -= 1.0
            dMaxY += 1.0
        }

        val padFrac = if (state.equalAspect) 0.12 else 0.08
        val spanX0 = dMaxX - dMinX
        val spanY0 = dMaxY - dMinY

        var minX = state.xMin ?: (dMinX - spanX0 * padFrac)
        var maxX = state.xMax ?: (dMaxX + spanX0 * padFrac)
        var minY = state.yMin ?: (dMinY - spanY0 * padFrac)
        var maxY = state.yMax ?: (dMaxY + spanY0 * padFrac)

        if (minX >= maxX) maxX = minX + 1.0
        if (minY >= maxY) maxY = minY + 1.0

        if (state.equalAspect) {
            val plotAspect = plotRect.width() / plotRect.height().coerceAtLeast(1f)
            val dataW = maxX - minX
            val dataH = maxY - minY
            val currentAspect = dataW / dataH
            if (currentAspect < plotAspect) {
                val targetW = dataH * plotAspect
                val cx = (minX + maxX) / 2.0
                minX = cx - targetW / 2.0
                maxX = cx + targetW / 2.0
            } else {
                val targetH = dataW / plotAspect
                val cy = (minY + maxY) / 2.0
                minY = cy - targetH / 2.0
                maxY = cy + targetH / 2.0
            }
        }

        fun toScreenX(x: Double): Float {
            return (plotRect.left + ((x - minX) / (maxX - minX)) * plotRect.width()).toFloat()
        }

        fun toScreenY(y: Double): Float {
            return (plotRect.bottom - ((y - minY) / (maxY - minY)) * plotRect.height()).toFloat()
        }

        // Grid
        val xTicks = state.customXTicks ?: niceTicks(minX, maxX, 7)
        val yTicks = state.customYTicks ?: niceTicks(minY, maxY, 6)

        if (state.showGrid && !state.axisOff) {
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = applyAlpha(gridColor, max(0.35f, state.gridAlpha))
                strokeWidth = 1.4f
                pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
            }
            for (xt in xTicks) {
                if (xt in minX..maxX) {
                    val sx = toScreenX(xt)
                    canvas.drawLine(sx, plotRect.top, sx, plotRect.bottom, gridPaint)
                }
            }
            for (yt in yTicks) {
                if (yt in minY..maxY) {
                    val sy = toScreenY(yt)
                    canvas.drawLine(plotRect.left, sy, plotRect.right, sy, gridPaint)
                }
            }
        }

        // Centered zero reference axes if inside viewport
        if (!state.axisOff) {
            val zeroAxisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = applyAlpha(axisColor, if (state.centerSpines) 0.9f else 0.45f)
                strokeWidth = if (state.centerSpines) 2.4f else 1.6f
            }
            if (0.0 in minY..maxY) {
                val zy = toScreenY(0.0)
                canvas.drawLine(plotRect.left, zy, plotRect.right, zy, zeroAxisPaint)
            }
            if (0.0 in minX..maxX) {
                val zx = toScreenX(0.0)
                canvas.drawLine(zx, plotRect.top, zx, plotRect.bottom, zeroAxisPaint)
            }
        }

        // Clip to plot area for data geometry/lines
        canvas.save()
        canvas.clipRect(plotRect)

        val legendEntries = mutableListOf<LegendEntry>()

        state.commands.forEachIndexed { idx, cmd ->
            when (cmd) {
                is PlotCommand.BarSeries -> {
                    val face = resolveColor(cmd.facecolor, idx, isDarkBg)
                    val edge = if (cmd.edgecolor != null && !isTransparentColorSpec(cmd.edgecolor)) {
                        resolveColor(cmd.edgecolor, idx, isDarkBg)
                    } else null
                    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = applyAlpha(face, cmd.alpha)
                    }
                    val edgePaint = edge?.let { ec ->
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            color = ec
                            strokeWidth = 2f
                        }
                    }
                    for (i in cmd.positions.indices) {
                        val p = cmd.positions[i]
                        val len = cmd.lengths[i]
                        val w = cmd.widths[i]
                        val base = cmd.baseOffsets[i]
                        val rect = if (cmd.horizontal) {
                            val sx1 = toScreenX(base)
                            val sx2 = toScreenX(base + len)
                            val sy1 = toScreenY(p + w / 2.0)
                            val sy2 = toScreenY(p - w / 2.0)
                            RectF(min(sx1, sx2), min(sy1, sy2), max(sx1, sx2), max(sy1, sy2))
                        } else {
                            val sx1 = toScreenX(p - w / 2.0)
                            val sx2 = toScreenX(p + w / 2.0)
                            val sy1 = toScreenY(base + len)
                            val sy2 = toScreenY(base)
                            RectF(min(sx1, sx2), min(sy1, sy2), max(sx1, sx2), max(sy1, sy2))
                        }
                        canvas.drawRect(rect, fillPaint)
                        if (edgePaint != null) canvas.drawRect(rect, edgePaint)
                    }
                    if (!cmd.label.isNullOrBlank()) {
                        legendEntries.add(LegendEntry(cmd.label, face))
                    }
                }

                is PlotCommand.FillPolygon -> {
                    val n = min(cmd.xs.size, cmd.ys.size)
                    if (n >= 2) {
                        val path = Path()
                        for (i in 0 until n) {
                            val sx = toScreenX(cmd.xs[i])
                            val sy = toScreenY(cmd.ys[i])
                            if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
                        }
                        if (cmd.closed) path.close()

                        if (!isTransparentColorSpec(cmd.facecolor)) {
                            val fillCol = resolveColor(cmd.facecolor, idx, isDarkBg)
                            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.FILL
                                color = applyAlpha(fillCol, cmd.alpha)
                            }
                            canvas.drawPath(path, fillPaint)
                        }
                        if (!isTransparentColorSpec(cmd.edgecolor)) {
                            val edgeCol = resolveColor(cmd.edgecolor ?: cmd.facecolor, idx, isDarkBg)
                            val strokePaint = makeStrokePaint(edgeCol, cmd.strokeWidth * 1.4f, cmd.lineStyle, 1f)
                            canvas.drawPath(path, strokePaint)
                        }
                        if (!cmd.label.isNullOrBlank()) {
                            legendEntries.add(LegendEntry(cmd.label, resolveColor(cmd.edgecolor ?: cmd.facecolor, idx, isDarkBg)))
                        }
                    }
                }

                is PlotCommand.WedgePatch -> {
                    val sx = toScreenX(cmd.cx)
                    val sy = toScreenY(cmd.cy)
                    val rx = abs(toScreenX(cmd.cx + cmd.radius) - sx)
                    val ry = abs(toScreenY(cmd.cy + cmd.radius) - sy)
                    val oval = RectF(sx - rx, sy - ry, sx + rx, sy + ry)
                    val path = Path().apply {
                        moveTo(sx, sy)
                        // Android arcTo clockwise downward Y -> negate Matplotlib CCW angles
                        val startA = (-cmd.theta2Deg).toFloat()
                        val sweep = (cmd.theta2Deg - cmd.theta1Deg).toFloat()
                        arcTo(oval, startA, sweep, false)
                        close()
                    }
                    if (!isTransparentColorSpec(cmd.facecolor)) {
                        val fillCol = resolveColor(cmd.facecolor, idx, isDarkBg)
                        canvas.drawPath(
                            path,
                            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.FILL
                                color = applyAlpha(fillCol, cmd.alpha)
                            }
                        )
                    }
                    if (!isTransparentColorSpec(cmd.edgecolor)) {
                        val edgeCol = resolveColor(cmd.edgecolor ?: cmd.facecolor, idx, isDarkBg)
                        canvas.drawPath(path, makeStrokePaint(edgeCol, cmd.strokeWidth * 1.4f, "-", 1f))
                    }
                }

                is PlotCommand.CirclePatch -> {
                    val sx = toScreenX(cmd.cx)
                    val sy = toScreenY(cmd.cy)
                    val rx = abs(toScreenX(cmd.cx + cmd.radius) - sx)
                    val ry = abs(toScreenY(cmd.cy + cmd.radius) - sy)
                    val oval = RectF(sx - rx, sy - ry, sx + rx, sy + ry)
                    if (cmd.fill && !isTransparentColorSpec(cmd.facecolor)) {
                        val fillCol = resolveColor(cmd.facecolor, idx, isDarkBg)
                        canvas.drawOval(
                            oval,
                            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.FILL
                                color = applyAlpha(fillCol, if (cmd.facecolor == null) 0.25f else cmd.alpha)
                            }
                        )
                    }
                    if (!isTransparentColorSpec(cmd.edgecolor)) {
                        val edgeCol = resolveColor(cmd.edgecolor ?: cmd.facecolor, idx, isDarkBg)
                        canvas.drawOval(oval, makeStrokePaint(edgeCol, cmd.strokeWidth * 1.4f, cmd.lineStyle, 1f))
                    }
                    if (!cmd.label.isNullOrBlank()) {
                        legendEntries.add(LegendEntry(cmd.label, resolveColor(cmd.edgecolor ?: cmd.facecolor, idx, isDarkBg)))
                    }
                }

                is PlotCommand.RectPatch -> {
                    val sx1 = toScreenX(cmd.x)
                    val sx2 = toScreenX(cmd.x + cmd.width)
                    val sy1 = toScreenY(cmd.y + cmd.height)
                    val sy2 = toScreenY(cmd.y)
                    val rect = RectF(min(sx1, sx2), min(sy1, sy2), max(sx1, sx2), max(sy1, sy2))
                    if (cmd.fill && !isTransparentColorSpec(cmd.facecolor)) {
                        val fillCol = resolveColor(cmd.facecolor, idx, isDarkBg)
                        canvas.drawRect(
                            rect,
                            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.FILL
                                color = applyAlpha(fillCol, cmd.alpha)
                            }
                        )
                    }
                    if (!isTransparentColorSpec(cmd.edgecolor)) {
                        val edgeCol = resolveColor(cmd.edgecolor ?: cmd.facecolor, idx, isDarkBg)
                        canvas.drawRect(rect, makeStrokePaint(edgeCol, cmd.strokeWidth * 1.4f, cmd.lineStyle, 1f))
                    }
                }

                is PlotCommand.ArcPatch -> {
                    val sx = toScreenX(cmd.cx)
                    val sy = toScreenY(cmd.cy)
                    val rx = abs(toScreenX(cmd.cx + cmd.width / 2.0) - sx)
                    val ry = abs(toScreenY(cmd.cy + cmd.height / 2.0) - sy)
                    val oval = RectF(sx - rx, sy - ry, sx + rx, sy + ry)
                    val edgeCol = resolveColor(cmd.edgecolor, idx, isDarkBg)
                    val paint = makeStrokePaint(edgeCol, cmd.strokeWidth * 1.4f, cmd.lineStyle, cmd.alpha)
                    canvas.save()
                    if (cmd.angleDeg != 0.0) {
                        canvas.rotate((-cmd.angleDeg).toFloat(), sx, sy)
                    }
                    val startA = (-cmd.theta2Deg).toFloat()
                    val sweep = (cmd.theta2Deg - cmd.theta1Deg).toFloat()
                    canvas.drawArc(oval, startA, sweep, false, paint)
                    canvas.restore()
                }

                is PlotCommand.RefLine -> {
                    val col = resolveColor(cmd.color, idx, isDarkBg)
                    val paint = makeStrokePaint(col, cmd.strokeWidth * 1.4f, cmd.lineStyle, cmd.alpha)
                    if (cmd.isHorizontal) {
                        val sy = toScreenY(cmd.position)
                        canvas.drawLine(plotRect.left, sy, plotRect.right, sy, paint)
                    } else {
                        val sx = toScreenX(cmd.position)
                        canvas.drawLine(sx, plotRect.top, sx, plotRect.bottom, paint)
                    }
                    if (!cmd.label.isNullOrBlank()) legendEntries.add(LegendEntry(cmd.label, col))
                }

                is PlotCommand.LineSeries -> {
                    val col = resolveColor(cmd.color, idx, isDarkBg)
                    val n = min(cmd.xs.size, cmd.ys.size)
                    if (n > 0) {
                        if (cmd.lineStyle != "none" && n >= 2) {
                            val strokePaint = makeStrokePaint(col, cmd.strokeWidth * 1.45f, cmd.lineStyle, cmd.alpha)
                            val path = Path()
                            var started = false
                            for (i in 0 until n) {
                                val xVal = cmd.xs[i]
                                val yVal = cmd.ys[i]
                                if (!xVal.isFinite() || !yVal.isFinite()) {
                                    started = false
                                    continue
                                }
                                val sx = toScreenX(xVal)
                                val sy = toScreenY(yVal)
                                // Split across huge asymptote jumps (like tan(x) or 1/x)
                                if (started && i > 0) {
                                    val prevY = toScreenY(cmd.ys[i - 1])
                                    if (abs(sy - prevY) > plotRect.height() * 1.25f) {
                                        started = false
                                    }
                                }
                                if (!started) {
                                    path.moveTo(sx, sy)
                                    started = true
                                } else {
                                    path.lineTo(sx, sy)
                                }
                            }
                            canvas.drawPath(path, strokePaint)
                        }
                        if (!cmd.marker.isNullOrBlank() && cmd.marker != "none") {
                            val mPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.FILL
                                color = applyAlpha(col, cmd.alpha)
                            }
                            val mR = (cmd.markerSize * 1.25f).coerceIn(4f, 16f)
                            for (i in 0 until n) {
                                if (cmd.xs[i].isFinite() && cmd.ys[i].isFinite()) {
                                    drawMarker(canvas, cmd.marker, toScreenX(cmd.xs[i]), toScreenY(cmd.ys[i]), mR, mPaint)
                                }
                            }
                        }
                        if (!cmd.label.isNullOrBlank()) legendEntries.add(LegendEntry(cmd.label, col))
                    }
                }

                is PlotCommand.ArrowCommand -> {
                    val col = resolveColor(cmd.color, idx, isDarkBg)
                    val sx1 = toScreenX(cmd.x1)
                    val sy1 = toScreenY(cmd.y1)
                    val sx2 = toScreenX(cmd.x2)
                    val sy2 = toScreenY(cmd.y2)
                    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = applyAlpha(col, cmd.alpha)
                        strokeWidth = cmd.strokeWidth * 1.5f
                        strokeCap = Paint.Cap.ROUND
                        style = Paint.Style.STROKE
                    }
                    canvas.drawLine(sx1, sy1, sx2, sy2, linePaint)
                    val headFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = applyAlpha(col, cmd.alpha)
                        style = Paint.Style.FILL
                    }
                    drawArrowHead(canvas, sx1, sy1, sx2, sy2, cmd.headSize * 1.3f, headFill)
                    if (cmd.doubleHeaded) {
                        drawArrowHead(canvas, sx2, sy2, sx1, sy1, cmd.headSize * 1.3f, headFill)
                    }
                    if (!cmd.label.isNullOrBlank()) legendEntries.add(LegendEntry(cmd.label, col))
                }

                is PlotCommand.ScatterSeries -> {
                    val col = resolveColor(cmd.color, idx, isDarkBg)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = applyAlpha(col, cmd.alpha)
                        style = Paint.Style.FILL
                    }
                    val n = min(cmd.xs.size, cmd.ys.size)
                    for (i in 0 until n) {
                        if (!cmd.xs[i].isFinite() || !cmd.ys[i].isFinite()) continue
                        val sVal = cmd.sizes?.getOrNull(i) ?: 36.0
                        val rPx = (sqrt(sVal.coerceIn(8.0, 600.0)).toFloat() * 1.25f).coerceIn(5f, 22f)
                        drawMarker(canvas, cmd.marker, toScreenX(cmd.xs[i]), toScreenY(cmd.ys[i]), rPx, paint)
                    }
                    if (!cmd.label.isNullOrBlank()) legendEntries.add(LegendEntry(cmd.label, col))
                }

                is PlotCommand.TextLabel, is PlotCommand.PieChart -> Unit
            }
        }

        canvas.restore()

        // Draw text labels outside clipRect too (only padded inside bitmap) so vertex labels near border never clip!
        for ((idx, cmd) in state.commands.withIndex()) {
            if (cmd is PlotCommand.TextLabel) {
                val sx = toScreenX(cmd.x)
                val sy = toScreenY(cmd.y)
                val col = if (cmd.color != null) resolveColor(cmd.color, idx, isDarkBg) else textColor
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = col
                    textSize = (cmd.fontSize * 1.9f).coerceIn(18f, 44f)
                    typeface = Typeface.create(
                        Typeface.DEFAULT,
                        if (cmd.bold) Typeface.BOLD else Typeface.NORMAL
                    )
                    textAlign = when (cmd.ha.lowercase()) {
                        "center", "centre" -> Paint.Align.CENTER
                        "right" -> Paint.Align.RIGHT
                        else -> Paint.Align.LEFT
                    }
                }
                val fm = paint.fontMetrics
                val dy = when (cmd.va.lowercase()) {
                    "center", "centre" -> -(fm.ascent + fm.descent) / 2f
                    "top" -> -fm.ascent
                    "bottom" -> -fm.descent
                    else -> 0f
                }
                if (cmd.boxed) {
                    val tw = paint.measureText(cmd.text)
                    val xLeft = when (paint.textAlign) {
                        Paint.Align.CENTER -> sx - tw / 2f - 8f
                        Paint.Align.RIGHT -> sx - tw - 8f
                        else -> sx - 8f
                    }
                    val boxRect = RectF(xLeft, sy + dy + fm.ascent - 4f, xLeft + tw + 16f, sy + dy + fm.descent + 4f)
                    canvas.drawRoundRect(
                        boxRect,
                        8f,
                        8f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (isDarkBg) 0xCC1E293B.toInt() else 0xCCF1F5F9.toInt()
                            style = Paint.Style.FILL
                        }
                    )
                }
                canvas.drawText(cmd.text, sx, sy + dy, paint)
            }
        }

        // Draw Axes frame, ticks & axis labels
        if (!state.axisOff) {
            val spinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = axisColor
                strokeWidth = 2.2f
                style = Paint.Style.STROKE
            }
            if (state.hideTopRightSpines || state.centerSpines) {
                canvas.drawLine(plotRect.left, plotRect.bottom, plotRect.right, plotRect.bottom, spinePaint)
                canvas.drawLine(plotRect.left, plotRect.top, plotRect.left, plotRect.bottom, spinePaint)
            } else {
                canvas.drawRect(plotRect, spinePaint)
            }

            val tickTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryTextColor
                textSize = 21f
                textAlign = Paint.Align.CENTER
            }
            xTicks.forEachIndexed { i, xt ->
                if (xt in minX..maxX) {
                    val sx = toScreenX(xt)
                    canvas.drawLine(sx, plotRect.bottom, sx, plotRect.bottom + 7f, spinePaint)
                    val lbl = state.customXTickLabels?.getOrNull(i) ?: formatTickNumber(xt)
                    canvas.drawText(lbl, sx, plotRect.bottom + 29f, tickTextPaint)
                }
            }

            val yTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryTextColor
                textSize = 21f
                textAlign = Paint.Align.RIGHT
            }
            yTicks.forEachIndexed { i, yt ->
                if (yt in minY..maxY) {
                    val sy = toScreenY(yt)
                    canvas.drawLine(plotRect.left - 7f, sy, plotRect.left, sy, spinePaint)
                    val lbl = state.customYTickLabels?.getOrNull(i) ?: formatTickNumber(yt)
                    canvas.drawText(lbl, plotRect.left - 12f, sy + 7f, yTickPaint)
                }
            }

            val axisLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            if (state.xLabel.isNotBlank()) {
                canvas.drawText(state.xLabel, plotRect.centerX(), heightPx - 18f, axisLabelPaint)
            }
            if (state.yLabel.isNotBlank()) {
                canvas.save()
                canvas.rotate(-90f, 34f, plotRect.centerY())
                canvas.drawText(state.yLabel, 34f, plotRect.centerY(), axisLabelPaint)
                canvas.restore()
            }
        }

        // Legend box (top-right inside plot)
        if (state.showLegend && legendEntries.isNotEmpty()) {
            val lPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 21f
            }
            val itemH = 30f
            val maxLblW = legendEntries.maxOf { lPaint.measureText(it.label) }
            val boxW = (maxLblW + 52f).coerceAtMost(plotRect.width() * 0.6f)
            val boxH = legendEntries.size * itemH + 18f
            val boxRect = RectF(plotRect.right - boxW - 12f, plotRect.top + 12f, plotRect.right - 12f, plotRect.top + 12f + boxH)
            canvas.drawRoundRect(
                boxRect,
                12f,
                12f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkBg) 0xD90F172A.toInt() else 0xE6FFFFFF.toInt()
                    style = Paint.Style.FILL
                }
            )
            canvas.drawRoundRect(
                boxRect,
                12f,
                12f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = axisColor
                    style = Paint.Style.STROKE
                    strokeWidth = 1.5f
                }
            )
            legendEntries.forEachIndexed { idx, entry ->
                val cy = boxRect.top + 22f + idx * itemH
                canvas.drawLine(
                    boxRect.left + 12f,
                    cy - 5f,
                    boxRect.left + 32f,
                    cy - 5f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = entry.color
                        strokeWidth = 4f
                        strokeCap = Paint.Cap.ROUND
                    }
                )
                canvas.drawText(entry.label, boxRect.left + 40f, cy, lPaint)
            }
        }

        return bitmap
    }

    private fun drawPieChart(
        canvas: Canvas,
        plotRect: RectF,
        pie: PlotCommand.PieChart,
        isDarkBg: Boolean,
        textColor: Int
    ) {
        val total = pie.values.sum().takeIf { it > 0.0 } ?: return
        val radius = min(plotRect.width(), plotRect.height()) * 0.36f
        val cx = plotRect.centerX()
        val cy = plotRect.centerY()
        var currentAngle = (-pie.startAngleDeg).toFloat()

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        pie.values.forEachIndexed { i, v ->
            if (v <= 0.0) return@forEachIndexed
            val sweep = ((v / total) * 360.0).toFloat()
            val midAngleDeg = currentAngle - sweep / 2f
            val midRad = Math.toRadians(midAngleDeg.toDouble())
            val explodeFrac = pie.explode.getOrNull(i)?.toFloat() ?: 0f
            val shift = explodeFrac * radius
            val scx = cx + (cos(midRad) * shift).toFloat()
            val scy = cy + (sin(midRad) * shift).toFloat()

            val col = resolveColor(pie.colors.getOrNull(i), i, isDarkBg)
            val oval = RectF(scx - radius, scy - radius, scx + radius, scy + radius)
            // Matplotlib advances counter-clockwise -> negative sweep in Canvas
            canvas.drawArc(
                oval,
                currentAngle,
                -sweep,
                true,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = col
                    style = Paint.Style.FILL
                }
            )
            canvas.drawArc(
                oval,
                currentAngle,
                -sweep,
                true,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkBg) 0xFF0B1220.toInt() else 0xFFFFFFFF.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                }
            )

            if (!pie.autopct.isNullOrBlank()) {
                val pct = (v / total) * 100.0
                val pctText = String.format(java.util.Locale.US, "%.1f%%", pct)
                val px = scx + (cos(midRad) * radius * 0.62f).toFloat()
                val py = scy + (sin(midRad) * radius * 0.62f).toFloat() + 7f
                canvas.drawText(pctText, px, py, pctPaint)
            }

            val lbl = pie.labels.getOrNull(i)
            if (!lbl.isNullOrBlank()) {
                val lx = scx + (cos(midRad) * radius * 1.24f).toFloat()
                val ly = scy + (sin(midRad) * radius * 1.24f).toFloat() + 7f
                canvas.drawText(lbl, lx, ly, labelPaint)
            }

            currentAngle -= sweep
        }
    }

    private fun makeStrokePaint(color: Int, width: Float, lineStyle: String, alpha: Float): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = applyAlpha(color, alpha)
            this.strokeWidth = width.coerceAtLeast(1.5f)
            this.style = Paint.Style.STROKE
            this.strokeCap = Paint.Cap.ROUND
            this.strokeJoin = Paint.Join.ROUND
            when (lineStyle) {
                "--" -> pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
                ":" -> pathEffect = DashPathEffect(floatArrayOf(4f, 10f), 0f)
                "-." -> pathEffect = DashPathEffect(floatArrayOf(18f, 8f, 4f, 8f), 0f)
            }
        }
    }

    private fun drawMarker(canvas: Canvas, marker: String, sx: Float, sy: Float, r: Float, paint: Paint) {
        when (marker) {
            "s" -> canvas.drawRect(sx - r, sy - r, sx + r, sy + r, paint)
            "^" -> {
                val p = Path().apply {
                    moveTo(sx, sy - r * 1.15f)
                    lineTo(sx + r, sy + r * 0.85f)
                    lineTo(sx - r, sy + r * 0.85f)
                    close()
                }
                canvas.drawPath(p, paint)
            }
            "x", "+" -> {
                val sp = Paint(paint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    strokeCap = Paint.Cap.ROUND
                }
                if (marker == "x") {
                    canvas.drawLine(sx - r, sy - r, sx + r, sy + r, sp)
                    canvas.drawLine(sx + r, sy - r, sx - r, sy + r, sp)
                } else {
                    canvas.drawLine(sx - r, sy, sx + r, sy, sp)
                    canvas.drawLine(sx, sy - r, sx, sy + r, sp)
                }
            }
            else -> canvas.drawCircle(sx, sy, r, paint)
        }
    }

    private fun drawArrowHead(canvas: Canvas, sx1: Float, sy1: Float, sx2: Float, sy2: Float, headLen: Float, paint: Paint) {
        val angle = atan2((sy2 - sy1).toDouble(), (sx2 - sx1).toDouble())
        val spread = 0.44
        val p1x = sx2 - (headLen * cos(angle - spread)).toFloat()
        val p1y = sy2 - (headLen * sin(angle - spread)).toFloat()
        val p2x = sx2 - (headLen * cos(angle + spread)).toFloat()
        val p2y = sy2 - (headLen * sin(angle + spread)).toFloat()
        val path = Path().apply {
            moveTo(sx2, sy2)
            lineTo(p1x, p1y)
            lineTo(p2x, p2y)
            close()
        }
        canvas.drawPath(path, paint)
    }

    internal fun niceTicks(minVal: Double, maxVal: Double, targetCount: Int): DoubleArray {
        val range = maxVal - minVal
        if (!range.isFinite() || range <= 0.0) return doubleArrayOf(minVal)
        val roughStep = range / max(1, targetCount - 1)
        val exp = floor(log10(roughStep))
        val mag = 10.0.pow(exp)
        val norm = roughStep / mag
        val niceNorm = when {
            norm < 1.5 -> 1.0
            norm < 3.0 -> 2.0
            norm < 7.0 -> 5.0
            else -> 10.0
        }
        val step = niceNorm * mag
        val start = ceil(minVal / step - 1e-9) * step
        val ticks = mutableListOf<Double>()
        var cur = start
        var guard = 0
        while (cur <= maxVal + step * 1e-6 && guard < 40) {
            ticks.add(if (abs(cur) < step * 1e-9) 0.0 else cur)
            cur += step
            guard++
        }
        return ticks.toDoubleArray()
    }

    internal fun formatTickNumber(v: Double): String {
        val clean = if (abs(v) < 1e-9) 0.0 else v
        val roundedInt = clean.roundToInt()
        return if (abs(clean - roundedInt) < 1e-6) {
            roundedInt.toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", clean).trimEnd('0').trimEnd('.')
        }
    }
}
