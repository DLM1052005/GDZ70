package com.example.data.geo

enum class GeoMapId(
    val code: String,
    val titleRu: String,
    val subtitleRu: String,
    val minLon: Float,
    val maxLon: Float,
    val minLat: Float,
    val maxLat: Float,
    val aspectCosLat: Float,
    val isPolarSouth: Boolean = false
) {
    WORLD(
        code = "WORLD",
        titleRu = "Карта мира",
        subtitleRu = "Все материки и океаны",
        minLon = -180f,
        maxLon = 180f,
        minLat = -86f,
        maxLat = 84f,
        aspectCosLat = 0.86f
    ),
    EURASIA(
        code = "EURASIA",
        titleRu = "Евразия",
        subtitleRu = "Материк, моря, проливы и страны",
        minLon = -16f,
        maxLon = 193f, // wraps Chukotka (lon < -160 -> lon + 360) seamlessly
        minLat = -12f,
        maxLat = 82f,
        aspectCosLat = 0.72f
    ),
    AFRICA(
        code = "AFRICA",
        titleRu = "Африка",
        subtitleRu = "Материк, Мадагаскар и прилегающие воды",
        minLon = -24f,
        maxLon = 58f,
        minLat = -38f,
        maxLat = 40f,
        aspectCosLat = 0.96f
    ),
    NORTH_AMERICA(
        code = "NORTH_AMERICA",
        titleRu = "Северная Америка",
        subtitleRu = "Материк, Гренландия и Карибский бассейн",
        minLon = -175f,
        maxLon = -12f,
        minLat = 5f,
        maxLat = 84f,
        aspectCosLat = 0.68f
    ),
    SOUTH_AMERICA(
        code = "SOUTH_AMERICA",
        titleRu = "Южная Америка",
        subtitleRu = "Материк, пролив Дрейка и прилегающие воды",
        minLon = -95f,
        maxLon = -28f,
        minLat = -60f,
        maxLat = 16f,
        aspectCosLat = 0.92f
    ),
    ANTARCTICA(
        code = "ANTARCTICA",
        titleRu = "Антарктида",
        subtitleRu = "Южная полярная проекция",
        minLon = -180f,
        maxLon = 180f,
        minLat = -90f,
        maxLat = -52f,
        aspectCosLat = 1.0f,
        isPolarSouth = true
    ),
    AUSTRALIA(
        code = "AUSTRALIA",
        titleRu = "Австралия и Океания",
        subtitleRu = "Австралия, Новая Зеландия и острова",
        minLon = 104f,
        maxLon = 184f,
        minLat = -50f,
        maxLat = 3f,
        aspectCosLat = 0.88f
    );

    companion object {
        fun fromRaw(raw: String): GeoMapId {
            val s = raw.trim().lowercase().replace('ё', 'е')
            return when {
                s.contains("eurasia") || s.contains("евраз") || s.contains("европ") || s.contains("азия") || s.contains("азии") -> EURASIA
                s.contains("africa") || s.contains("африк") -> AFRICA
                s.contains("north_america") || s.contains("северн") && s.contains("америк") -> NORTH_AMERICA
                s.contains("south_america") || s.contains("южн") && s.contains("америк") -> SOUTH_AMERICA
                s.contains("antarct") || s.contains("антаркт") || s.contains("южный полюс") -> ANTARCTICA
                s.contains("austral") || s.contains("австрал") || s.contains("океани") -> AUSTRALIA
                else -> WORLD
            }
        }
    }
}

enum class GeoObjectKind(val labelRu: String) {
    COUNTRY("страна"),
    CITY("город"),
    SEA("море"),
    OCEAN("океан"),
    STRAIT("пролив"),
    GULF("залив"),
    ISLAND("остров"),
    PENINSULA("полуостров"),
    MOUNTAIN("горы"),
    PLAIN("равнина"),
    RIVER("река"),
    LAKE("озеро"),
    CAPE("мыс"),
    STATION("станция"),
    OTHER("объект");

    companion object {
        fun fromRaw(raw: String): GeoObjectKind {
            val s = raw.trim().lowercase().replace('ё', 'е')
            return when {
                s.contains("стран") || s.contains("госуд") || s == "country" -> COUNTRY
                s.contains("город") || s.contains("столиц") || s == "city" -> CITY
                s.contains("море") || s.contains("моря") || s == "sea" -> SEA
                s.contains("океан") || s == "ocean" -> OCEAN
                s.contains("пролив") || s == "strait" -> STRAIT
                s.contains("залив") || s.contains("бухт") || s == "gulf" || s == "bay" -> GULF
                s.contains("полуостров") || s == "peninsula" -> PENINSULA
                s.contains("остров") || s.contains("архипелаг") || s == "island" -> ISLAND
                s.contains("гор") || s.contains("хреб") || s.contains("пик") || s.contains("вулкан") || s == "mountain" -> MOUNTAIN
                s.contains("равнин") || s.contains("низм") || s.contains("плоскогор") || s.contains("пустын") || s == "plain" -> PLAIN
                s.contains("рек") || s == "river" -> RIVER
                s.contains("озер") || s == "lake" -> LAKE
                s.contains("мыс") || s == "cape" -> CAPE
                s.contains("станц") || s.contains("полюс") || s == "station" -> STATION
                else -> OTHER
            }
        }
    }
}

data class GeoPoint(
    val lon: Float,
    val lat: Float
)

data class GeoMapMarker(
    val number: Int,
    val name: String,
    val kind: GeoObjectKind,
    val lon: Float,
    val lat: Float,
    val isGridCoord: Boolean = false
)

data class ParsedGeoMap(
    val mapId: GeoMapId,
    val title: String,
    val markers: List<GeoMapMarker>,
    val highlightedCountries: List<String> = emptyList(),
    val pathPoints: List<GeoPoint> = emptyList()
)

data class VectorCountry(
    val id: String,
    val nameRu: String,
    val continent: String,
    val isIceDominant: Boolean,
    val rings: List<List<GeoPoint>>
)

data class WorldVectorData(
    val countries: List<VectorCountry>,
    val glaciers: List<List<GeoPoint>>,
    val lakes: List<List<GeoPoint>>
)
