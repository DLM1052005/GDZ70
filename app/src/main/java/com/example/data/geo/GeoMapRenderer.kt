package com.example.data.geo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

object GeoMapRenderer {

    data class RenderResult(
        val bitmap: Bitmap,
        val mapId: GeoMapId
    )

    private data class BaseLabel(
        val text: String,
        val lon: Float,
        val lat: Float,
        val isOcean: Boolean
    )

    private val baseLabels = listOf(
        // Continents (minimalist clean atlas labels)
        BaseLabel("ЕВРАЗИЯ", 78f, 54f, isOcean = false),
        BaseLabel("АФРИКА", 20f, 7f, isOcean = false),
        BaseLabel("СЕВЕРНАЯ\nАМЕРИКА", -101f, 47f, isOcean = false),
        BaseLabel("ЮЖНАЯ\nАМЕРИКА", -59f, -14f, isOcean = false),
        BaseLabel("АНТАРКТИДА", 55f, -77f, isOcean = false),
        BaseLabel("АВСТРАЛИЯ", 134f, -25f, isOcean = false),
        // Oceans
        BaseLabel("Тихий океан", -148f, 4f, isOcean = true),
        BaseLabel("Тихий океан", 156f, 16f, isOcean = true),
        BaseLabel("Атлантический\nокеан", -36f, 19f, isOcean = true),
        BaseLabel("Индийский\nокеан", 78f, -18f, isOcean = true),
        BaseLabel("Северный Ледовитый океан", 55f, 80.5f, isOcean = true),
        BaseLabel("Южный океан", 10f, -61.5f, isOcean = true)
    )

    fun render(
        context: Context,
        parsed: ParsedGeoMap,
        targetWidth: Int = 1480
    ): RenderResult {
        val vectors = GeoVectorRepository.getWorldVectors(context)
        val mapId = parsed.mapId
        val height = computeBitmapHeight(mapId, targetWidth)

        val bmp = Bitmap.createBitmap(targetWidth, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pad = targetWidth * 0.032f
        val plotLeft = pad
        val plotTop = pad
        val plotRight = targetWidth - pad
        val plotBottom = height - pad

        // 1. Futuristic Deep-Ocean Gradient Background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(0xFF030B16.toInt(), 0xFF07162A.toInt(), 0xFF040E1C.toInt()),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, targetWidth.toFloat(), height.toFloat(), bgPaint)

        // 2. Graticule Cyber Grid (15 / 30 deg lines)
        drawGraticule(canvas, mapId, plotLeft, plotTop, plotRight, plotBottom)

        val highlightNames = buildSet {
            parsed.highlightedCountries.forEach { add(normalizeCountryMatch(it)) }
            parsed.markers.filter { it.kind == GeoObjectKind.COUNTRY }
                .forEach { add(normalizeCountryMatch(it.name)) }
        }

        // 3. Draw Land & Antarctica (clip to map frame)
        canvas.save()
        canvas.clipRect(plotLeft, plotTop, plotRight, plotBottom)

        val landFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFF156339.toInt() // Vibrant futuristic emerald land
        }
        val landGlowStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF22C55E.toInt() // Neon cyber green coastline
            strokeWidth = 1.8f
            strokeJoin = Paint.Join.ROUND
        }
        val countryBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x556EE7B7.toInt() // Clean subtle border
            strokeWidth = 1.0f
            strokeJoin = Paint.Join.ROUND
        }
        val iceFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFFF1F5F9.toInt() // Clean polar icy white
        }
        val iceStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF7DD3FC.toInt() // Crisp frost cyan edge
            strokeWidth = 1.6f
            strokeJoin = Paint.Join.ROUND
        }
        val lakeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFF051122.toInt() // Match ocean depth
        }
        val lakeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF34D399.toInt()
            strokeWidth = 1.1f
        }
        val highlightFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0x4D38BDF8.toInt()
        }
        val highlightBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF38BDF8.toInt()
            strokeWidth = 2.8f
            strokeJoin = Paint.Join.ROUND
        }

        // First pass: Non-Antarctica green countries (fill + coastline glow)
        for (country in vectors.countries) {
            if (country.isIceDominant) continue
            if (!isCountryPotentiallyInMap(country, mapId)) continue
            val isHighlighted = normalizeCountryMatch(country.nameRu) in highlightNames ||
                country.id.lowercase() in highlightNames
            for (ring in country.rings) {
                val path = buildProjectedPath(ring, mapId, plotLeft, plotTop, plotRight, plotBottom) ?: continue
                canvas.drawPath(path, landFillPaint)
                if (isHighlighted) {
                    canvas.drawPath(path, highlightFillPaint)
                }
            }
        }

        // Second pass: Green country borders + coastlines
        for (country in vectors.countries) {
            if (country.isIceDominant) continue
            if (!isCountryPotentiallyInMap(country, mapId)) continue
            val isHighlighted = normalizeCountryMatch(country.nameRu) in highlightNames ||
                country.id.lowercase() in highlightNames
            for (ring in country.rings) {
                val path = buildProjectedPath(ring, mapId, plotLeft, plotTop, plotRight, plotBottom) ?: continue
                canvas.drawPath(path, if (isHighlighted) highlightBorderPaint else countryBorderPaint)
                if (mapId != GeoMapId.ANTARCTICA) {
                    canvas.drawPath(path, landGlowStroke)
                }
            }
        }

        // Third pass: Antarctica + White Glaciated Polar Regions (pure white with icy outline!)
        for (country in vectors.countries) {
            if (!country.isIceDominant) continue
            for (ring in country.rings) {
                val fillPath = buildProjectedPath(ring, mapId, plotLeft, plotTop, plotRight, plotBottom) ?: continue
                canvas.drawPath(fillPath, iceFillPaint)
                val strokePath = if (mapId.isPolarSouth) {
                    buildPolarCoastStrokePath(ring, mapId, plotLeft, plotTop, plotRight, plotBottom)
                } else {
                    fillPath
                }
                if (strokePath != null) canvas.drawPath(strokePath, iceStrokePaint)
            }
        }
        for (iceRing in vectors.glaciers) {
            val fillPath = buildProjectedPath(iceRing, mapId, plotLeft, plotTop, plotRight, plotBottom) ?: continue
            canvas.drawPath(fillPath, iceFillPaint)
            val strokePath = if (mapId.isPolarSouth) {
                buildPolarCoastStrokePath(iceRing, mapId, plotLeft, plotTop, plotRight, plotBottom)
            } else {
                fillPath
            }
            if (strokePath != null) canvas.drawPath(strokePath, iceStrokePaint)
        }

        // Fourth pass: Major inland lakes (Baikal, Victoria, Great Lakes, etc.)
        for (lakeRing in vectors.lakes) {
            val path = buildProjectedPath(lakeRing, mapId, plotLeft, plotTop, plotRight, plotBottom) ?: continue
            canvas.drawPath(path, lakeFillPaint)
            canvas.drawPath(path, lakeStrokePaint)
        }

        // 4. Minimalist Russian Base Labels (Oceans & Continents)
        drawBaseLabels(canvas, mapId, plotLeft, plotTop, plotRight, plotBottom)

        // 5. Optional Route Line
        if (parsed.pathPoints.size >= 2) {
            val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = 0xFFFACC15.toInt()
                strokeWidth = 3.2f
                pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
                strokeCap = Paint.Cap.ROUND
            }
            val routePath = Path()
            var started = false
            for (pt in parsed.pathPoints) {
                val p = projectPoint(pt.lon, pt.lat, mapId, plotLeft, plotTop, plotRight, plotBottom) ?: continue
                if (!started) {
                    routePath.moveTo(p.x, p.y)
                    started = true
                } else {
                    routePath.lineTo(p.x, p.y)
                }
            }
            if (started) canvas.drawPath(routePath, routePaint)
        }

        // 6. Numbered Pin Markers (1, 2, 3...) at Exact Coordinates
        drawNumberedMarkers(canvas, parsed.markers, mapId, plotLeft, plotTop, plotRight, plotBottom)

        canvas.restore()

        // Outer futuristic frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x5522D3EE.toInt()
            strokeWidth = 2.0f
        }
        canvas.drawRect(plotLeft, plotTop, plotRight, plotBottom, framePaint)

        return RenderResult(bitmap = bmp, mapId = mapId)
    }

    private fun computeBitmapHeight(mapId: GeoMapId, width: Int): Int {
        if (mapId.isPolarSouth) return width
        val dLon = mapId.maxLon - mapId.minLon
        val dLat = mapId.maxLat - mapId.minLat
        val ratio = (dLat / (dLon * mapId.aspectCosLat)).coerceIn(0.48f, 1.08f)
        return (width * ratio).toInt().coerceIn(720, 1480)
    }

    internal fun projectPoint(
        lonDeg: Float,
        latDeg: Float,
        mapId: GeoMapId,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): PointF? {
        val w = right - left
        val h = bottom - top
        if (mapId.isPolarSouth) {
            if (latDeg > mapId.maxLat + 8f) return null
            val cx = (left + right) * 0.5f
            val cy = (top + bottom) * 0.5f
            val radiusMax = minOf(w, h) * 0.48f
            val colatFrac = ((90f + latDeg) / (90f - mapId.maxLat)).coerceIn(0f, 1.12f)
            val r = colatFrac * radiusMax
            val rad = Math.toRadians(lonDeg.toDouble())
            val x = cx + (r * sin(rad)).toFloat()
            val y = cy - (r * cos(rad)).toFloat()
            return PointF(x, y)
        }

        val unwrappedLon = unwrapLonForMap(lonDeg, mapId)
        val xFrac = (unwrappedLon - mapId.minLon) / (mapId.maxLon - mapId.minLon)
        val yFrac = (mapId.maxLat - latDeg) / (mapId.maxLat - mapId.minLat)
        return PointF(left + xFrac * w, top + yFrac * h)
    }

    private fun unwrapLonForMap(lonDeg: Float, mapId: GeoMapId): Float {
        return when {
            (mapId == GeoMapId.EURASIA || mapId == GeoMapId.AUSTRALIA) && lonDeg < -150f -> lonDeg + 360f
            else -> lonDeg
        }
    }

    private fun isCountryPotentiallyInMap(country: VectorCountry, mapId: GeoMapId): Boolean {
        if (mapId == GeoMapId.WORLD) return true
        for (ring in country.rings) {
            for (pt in ring) {
                if (mapId.isPolarSouth) {
                    if (pt.lat <= mapId.maxLat + 4f) return true
                } else {
                    val uLon = unwrapLonForMap(pt.lon, mapId)
                    if (uLon in (mapId.minLon - 5f)..(mapId.maxLon + 5f) &&
                        pt.lat in (mapId.minLat - 5f)..(mapId.maxLat + 5f)
                    ) {
                        return true
                    }
                }
            }
        }
        return false
    }

    private fun buildProjectedPath(
        ring: List<GeoPoint>,
        mapId: GeoMapId,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): Path? {
        if (ring.size < 3) return null
        val path = Path()
        val w = right - left
        var prevX = 0f
        var started = false
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE

        for (pt in ring) {
            val projected = projectPoint(pt.lon, pt.lat, mapId, left, top, right, bottom) ?: continue
            if (!started) {
                path.moveTo(projected.x, projected.y)
                started = true
            } else {
                if (!mapId.isPolarSouth && abs(projected.x - prevX) > w * 0.65f && pt.lat > -88.5f) {
                    path.moveTo(projected.x, projected.y)
                } else {
                    path.lineTo(projected.x, projected.y)
                }
            }
            prevX = projected.x
            if (projected.x < minX) minX = projected.x
            if (projected.x > maxX) maxX = projected.x
            if (projected.y < minY) minY = projected.y
            if (projected.y > maxY) maxY = projected.y
        }
        if (!started) return null
        if (maxX < left - 40f || minX > right + 40f || maxY < top - 40f || minY > bottom + 40f) {
            return null
        }
        path.close()
        return path
    }

    private fun buildPolarCoastStrokePath(
        ring: List<GeoPoint>,
        mapId: GeoMapId,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): Path? {
        if (ring.size < 3) return null
        val path = Path()
        var hasSegment = false
        var penDown = false
        for (pt in ring) {
            if (pt.lat <= -87.5f) {
                penDown = false
                continue
            }
            val projected = projectPoint(pt.lon, pt.lat, mapId, left, top, right, bottom)
            if (projected == null) {
                penDown = false
                continue
            }
            if (!penDown) {
                path.moveTo(projected.x, projected.y)
                penDown = true
            } else {
                path.lineTo(projected.x, projected.y)
                hasSegment = true
            }
        }
        return if (hasSegment) path else null
    }

    private fun drawGraticule(
        canvas: Canvas,
        mapId: GeoMapId,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ) {
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x1E38BDF8.toInt()
            strokeWidth = 1.0f
        }
        val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x3A22D3EE.toInt()
            strokeWidth = 1.4f
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x997DD3FC.toInt()
            textSize = 18f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }

        if (mapId.isPolarSouth) {
            val cx = (left + right) * 0.5f
            val cy = (top + bottom) * 0.5f
            val radiusMax = minOf(right - left, bottom - top) * 0.48f
            for (lat in listOf(-80f, -70f, -60f, -52f)) {
                val r = ((90f + lat) / (90f - mapId.maxLat)) * radiusMax
                canvas.drawCircle(cx, cy, r, if (lat == -66f) eqPaint else gridPaint)
            }
            for (lonDeg in 0 until 360 step 30) {
                val rad = Math.toRadians(lonDeg.toDouble())
                val ex = cx + (radiusMax * sin(rad)).toFloat()
                val ey = cy - (radiusMax * cos(rad)).toFloat()
                canvas.drawLine(cx, cy, ex, ey, gridPaint)
                val label = when {
                    lonDeg == 0 -> "0°"
                    lonDeg == 180 -> "180°"
                    lonDeg < 180 -> "${lonDeg}°в.д."
                    else -> "${360 - lonDeg}°з.д."
                }
                val lx = cx + ((radiusMax + 18f) * sin(rad)).toFloat()
                val ly = cy - ((radiusMax + 18f) * cos(rad)).toFloat() + 6f
                canvas.drawText(label, lx, ly, tickPaint)
            }
            return
        }

        val step = if (mapId == GeoMapId.WORLD) 30 else 15
        var lon = ((mapId.minLon.toInt() / step) * step)
        while (lon <= mapId.maxLon.toInt()) {
            if (lon >= mapId.minLon && lon <= mapId.maxLon) {
                val x = left + ((lon - mapId.minLon) / (mapId.maxLon - mapId.minLon)) * (right - left)
                canvas.drawLine(x, top, x, bottom, if (lon == 0) eqPaint else gridPaint)
                val dispLon = if (lon > 180) lon - 360 else lon
                val suffix = when {
                    dispLon == 0 || dispLon == 180 || dispLon == -180 -> "°"
                    dispLon > 0 -> "°в"
                    else -> "°з"
                }
                val labelText = "${abs(dispLon)}$suffix"
                canvas.drawText(labelText, x, top - 8f, tickPaint)
            }
            lon += step
        }

        tickPaint.textAlign = Paint.Align.RIGHT
        var lat = ((mapId.minLat.toInt() / step) * step)
        while (lat <= mapId.maxLat.toInt()) {
            if (lat >= mapId.minLat && lat <= mapId.maxLat) {
                val y = top + ((mapId.maxLat - lat) / (mapId.maxLat - mapId.minLat)) * (bottom - top)
                canvas.drawLine(left, y, right, y, if (lat == 0) eqPaint else gridPaint)
                val suffix = when {
                    lat == 0 -> "°"
                    lat > 0 -> "°с"
                    else -> "°ю"
                }
                if (lat % 30 == 0 || mapId != GeoMapId.WORLD) {
                    canvas.drawText("${abs(lat)}$suffix", left - 6f, y + 6f, tickPaint)
                }
            }
            lat += step
        }
    }

    private fun drawBaseLabels(
        canvas: Canvas,
        mapId: GeoMapId,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ) {
        val continentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCA7F3D0.toInt()
            textSize = if (mapId == GeoMapId.WORLD) 22f else 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(4f, 0f, 1f, 0xCC020617.toInt())
        }
        val oceanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xAA7DD3FC.toInt()
            textSize = if (mapId == GeoMapId.WORLD) 20f else 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
            textAlign = Paint.Align.CENTER
            setShadowLayer(4f, 0f, 1f, 0xCC020617.toInt())
        }
        val polarContinentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCC0F172A.toInt()
            textSize = if (mapId == GeoMapId.WORLD) 20f else 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        for (lbl in baseLabels) {
            if (!lbl.isOcean && mapId == GeoMapId.ANTARCTICA && lbl.text != "АНТАРКТИДА") continue
            val pt = projectPoint(lbl.lon, lbl.lat, mapId, left, top, right, bottom) ?: continue
            if (pt.x < left + 30f || pt.x > right - 30f || pt.y < top + 24f || pt.y > bottom - 20f) continue

            val paint = when {
                lbl.isOcean -> oceanPaint
                lbl.text == "АНТАРКТИДА" -> polarContinentPaint
                else -> continentPaint
            }
            val lines = lbl.text.split('\n')
            val lineHeight = paint.textSize * 1.15f
            lines.forEachIndexed { idx, line ->
                val y = pt.y + (idx - (lines.size - 1) * 0.5f) * lineHeight
                canvas.drawText(line, pt.x, y, paint)
            }
        }
    }

    private fun drawNumberedMarkers(
        canvas: Canvas,
        markers: List<GeoMapMarker>,
        mapId: GeoMapId,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ) {
        if (markers.isEmpty()) return

        val placedBadges = mutableListOf<PointF>()
        val radius = 19f

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFFFACC15.toInt()
        }
        val leaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xCC38BDF8.toInt()
            strokeWidth = 2.0f
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0x5522D3EE.toInt()
        }
        val badgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFF061529.toInt()
        }
        val badgeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.0f
        }
        val numTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val offsets = listOf(
            0f to 0f,
            30f to -30f,
            -30f to -30f,
            34f to 26f,
            -34f to 26f,
            0f to -40f,
            0f to 40f,
            46f to 0f,
            -46f to 0f
        )

        for (m in markers) {
            val anchor = projectPoint(m.lon, m.lat, mapId, left, top, right, bottom) ?: continue
            val ax = anchor.x.coerceIn(left + 14f, right - 14f)
            val ay = anchor.y.coerceIn(top + 14f, bottom - 14f)

            var bx = ax
            var by = ay
            for ((dx, dy) in offsets) {
                val cx = (ax + dx).coerceIn(left + radius + 4f, right - radius - 4f)
                val cy = (ay + dy).coerceIn(top + radius + 4f, bottom - radius - 4f)
                val overlaps = placedBadges.any { hypot(it.x - cx, it.y - cy) < radius * 2.15f }
                bx = cx
                by = cy
                if (!overlaps) break
            }
            placedBadges.add(PointF(bx, by))

            // Draw leader line & exact pinpoint dot if badge shifted away from exact coordinate
            if (hypot(bx - ax, by - ay) > 4f) {
                canvas.drawLine(ax, ay, bx, by, leaderPaint)
                canvas.drawCircle(ax, ay, 5.5f, dotPaint)
            }

            badgeStrokePaint.color = markerAccentColor(m.kind)
            canvas.drawCircle(bx, by, radius + 5f, glowPaint)
            canvas.drawCircle(bx, by, radius, badgeFillPaint)
            canvas.drawCircle(bx, by, radius, badgeStrokePaint)

            val textY = by - (numTextPaint.descent() + numTextPaint.ascent()) * 0.5f
            canvas.drawText(m.number.toString(), bx, textY, numTextPaint)
        }
    }

    private fun markerAccentColor(kind: GeoObjectKind): Int {
        return when (kind) {
            GeoObjectKind.SEA, GeoObjectKind.OCEAN, GeoObjectKind.STRAIT, GeoObjectKind.GULF, GeoObjectKind.LAKE, GeoObjectKind.RIVER -> 0xFF22D3EE.toInt()
            GeoObjectKind.CITY, GeoObjectKind.STATION -> 0xFFFACC15.toInt()
            GeoObjectKind.MOUNTAIN, GeoObjectKind.CAPE -> 0xFFFB923C.toInt()
            GeoObjectKind.COUNTRY, GeoObjectKind.ISLAND, GeoObjectKind.PENINSULA -> 0xFF4ADE80.toInt()
            else -> 0xFFA78BFA.toInt()
        }
    }

    private fun normalizeCountryMatch(raw: String): String {
        return raw.trim().lowercase().replace('ё', 'е')
    }
}
