package com.example.data.geo

fun parseGeoMapBlock(raw: String): ParsedGeoMap {
    var mapId: GeoMapId? = null
    var title = ""
    val markers = mutableListOf<GeoMapMarker>()
    val highlightedCountries = mutableListOf<String>()
    val pathPoints = mutableListOf<GeoPoint>()
    var autoNumber = 1
    var section = "" // "markers" | "borders" | "route"

    for (lineRaw in raw.replace("\r\n", "\n").lines()) {
        val line = lineRaw.trim()
        if (line.isEmpty()) continue
        val lower = line.lowercase().replace('ё', 'е')

        when {
            lower.startsWith("карта:") || lower.startsWith("map:") || lower.startsWith("регион:") -> {
                mapId = GeoMapId.fromRaw(line.substringAfter(':').trim())
                section = ""
            }
            lower.startsWith("заголовок:") || lower.startsWith("название:") || lower.startsWith("тема:") || lower.startsWith("title:") -> {
                title = line.substringAfter(':').trim()
                section = ""
            }
            lower.startsWith("границы:") || lower.startsWith("страны:") || lower.startsWith("borders:") -> {
                section = "borders"
                val tail = line.substringAfter(':').trim()
                if (tail.isNotEmpty() && !tail.equals("нет", true)) {
                    highlightedCountries.addAll(
                        tail.split(',', ';', '|').map { it.trim() }.filter { it.isNotEmpty() }
                    )
                }
            }
            lower.startsWith("маршрут:") || lower.startsWith("линия:") || lower.startsWith("route:") -> {
                section = "route"
                val tail = line.substringAfter(':').trim()
                parseRoutePoints(tail).forEach { pathPoints.add(it) }
            }
            lower.startsWith("метки:") || lower.startsWith("объекты:") || lower.startsWith("точки:") || lower.startsWith("markers:") -> {
                section = "markers"
                val tail = line.substringAfter(':').trim()
                if (tail.isNotEmpty() && tail.contains('|')) {
                    parseGeoMarkerLine(tail, autoNumber)?.let { m ->
                        markers.add(m)
                        autoNumber = maxOf(autoNumber + 1, m.number + 1)
                    }
                }
            }
            section == "borders" && !line.contains('|') -> {
                highlightedCountries.addAll(
                    line.removePrefix("-").removePrefix("•")
                        .split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
                )
            }
            section == "route" && !line.contains('|') -> {
                parseRoutePoints(line.removePrefix("-").removePrefix("•").trim()).forEach { pathPoints.add(it) }
            }
            line.contains('|') -> {
                section = "markers"
                parseGeoMarkerLine(line, autoNumber)?.let { m ->
                    markers.add(m)
                    autoNumber = maxOf(autoNumber + 1, m.number + 1)
                }
            }
        }
    }

    val resolvedMap = mapId ?: inferBestMapForMarkers(markers)
    val finalTitle = title.ifBlank { resolvedMap.titleRu }

    return ParsedGeoMap(
        mapId = resolvedMap,
        title = finalTitle,
        markers = markers,
        highlightedCountries = highlightedCountries.distinct(),
        pathPoints = pathPoints
    )
}

private fun parseGeoMarkerLine(line: String, fallbackNum: Int): GeoMapMarker? {
    val clean = line.removePrefix("-").removePrefix("•").trim()
    val cols = clean.split('|').map { it.trim() }
    if (cols.isEmpty()) return null

    var idx = 0
    val firstInt = cols[0].removeSuffix(".").removeSuffix(")").toIntOrNull()
    val number = if (firstInt != null && cols.size >= 2) {
        idx = 1
        firstInt
    } else {
        fallbackNum
    }

    val name = cols.getOrNull(idx)?.trim().orEmpty()
    if (name.isBlank()) return null

    val colNext = cols.getOrNull(idx + 1).orEmpty().trim()
    val maybeLonDirect = colNext.replace(',', '.').toFloatOrNull()
    val kind: GeoObjectKind
    val lonStr: String?
    val latStr: String?

    if (maybeLonDirect != null && cols.size >= idx + 3) {
        // Format: num | Name | lon | lat
        kind = GeoGazetteer.findByName(name)?.kind ?: GeoObjectKind.OTHER
        lonStr = colNext
        latStr = cols.getOrNull(idx + 2)
    } else {
        // Format: num | Name | kind | lon | lat   OR   num | Name | kind | (lon, lat)
        kind = if (colNext.isBlank() || colNext == "-") {
            GeoGazetteer.findByName(name)?.kind ?: GeoObjectKind.OTHER
        } else {
            GeoObjectKind.fromRaw(colNext)
        }
        val coordCol = cols.getOrNull(idx + 2).orEmpty().trim()
        if (coordCol.contains(',')) {
            val parts = coordCol.removePrefix("(").removeSuffix(")").split(',').map { it.trim() }
            lonStr = parts.getOrNull(0)
            latStr = parts.getOrNull(1)
        } else {
            lonStr = coordCol
            latStr = cols.getOrNull(idx + 3)
        }
    }

    val rawLon = lonStr?.replace("°", "")?.replace(',', '.')?.toFloatOrNull()
    val rawLat = latStr?.replace("°", "")?.replace(',', '.')?.toFloatOrNull()
    val resolved = GeoGazetteer.resolveCoordinates(name, rawLon, rawLat) ?: return null

    return GeoMapMarker(
        number = number,
        name = name,
        kind = kind,
        lon = resolved.lon,
        lat = resolved.lat
    )
}

private fun parseRoutePoints(raw: String): List<GeoPoint> {
    if (raw.isBlank()) return emptyList()
    val result = mutableListOf<GeoPoint>()
    val tokens = raw.split("->", "—", ";").map { it.trim() }.filter { it.isNotEmpty() }
    for (tok in tokens) {
        val pairMatch = Regex("\\(?\\s*(-?\\d+(?:[.,]\\d+)?)\\s*[,; ]\\s*(-?\\d+(?:[.,]\\d+)?)\\s*\\)?").find(tok)
        if (pairMatch != null) {
            val lon = pairMatch.groupValues[1].replace(',', '.').toFloatOrNull()
            val lat = pairMatch.groupValues[2].replace(',', '.').toFloatOrNull()
            if (lon != null && lat != null) {
                result.add(GeoPoint(lon.coerceIn(-180f, 180f), lat.coerceIn(-90f, 90f)))
                continue
            }
        }
        GeoGazetteer.findByName(tok)?.let { entry ->
            result.add(GeoPoint(entry.lon, entry.lat))
        }
    }
    return result
}

private fun inferBestMapForMarkers(markers: List<GeoMapMarker>): GeoMapId {
    if (markers.isEmpty()) return GeoMapId.WORLD
    val preferredMaps = markers.mapNotNull { m ->
        GeoGazetteer.findByName(m.name)?.preferredMap
    }.distinct()
    return if (preferredMaps.size == 1) preferredMaps.first() else GeoMapId.WORLD
}
