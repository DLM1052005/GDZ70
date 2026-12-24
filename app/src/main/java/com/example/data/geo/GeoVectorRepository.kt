package com.example.data.geo

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.InputStream

object GeoVectorRepository {
    @Volatile
    private var cachedData: WorldVectorData? = null

    fun getWorldVectors(context: Context): WorldVectorData {
        cachedData?.let { return it }
        synchronized(this) {
            cachedData?.let { return it }
            val loaded = loadFromContext(context)
            cachedData = loaded
            return loaded
        }
    }

    private fun loadFromContext(context: Context): WorldVectorData {
        val rawJson = try {
            context.assets.open("geo/world_vector.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: Throwable) {
            openTestFallbackStream()?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        }
        if (rawJson.isBlank()) {
            return WorldVectorData(emptyList(), emptyList(), emptyList())
        }
        return parseWorldVectorJson(rawJson)
    }

    private fun openTestFallbackStream(): InputStream? {
        val candidates = listOf(
            File("app/src/main/assets/geo/world_vector.json"),
            File("src/main/assets/geo/world_vector.json")
        )
        return candidates.firstOrNull { it.exists() }?.inputStream()
    }

    internal fun parseWorldVectorJson(rawJson: String): WorldVectorData {
        val root = JSONObject(rawJson)

        val countriesArr = root.optJSONArray("c")
        val countries = if (countriesArr != null) {
            buildList(countriesArr.length()) {
                for (i in 0 until countriesArr.length()) {
                    val cObj = countriesArr.getJSONObject(i)
                    val pArr = cObj.optJSONArray("p") ?: continue
                    val rings = buildList(pArr.length()) {
                        for (r in 0 until pArr.length()) {
                            val ringArr = pArr.getJSONArray(r)
                            val pts = buildList(ringArr.length()) {
                                for (k in 0 until ringArr.length()) {
                                    val pt = ringArr.getJSONArray(k)
                                    add(GeoPoint(pt.getDouble(0).toFloat(), pt.getDouble(1).toFloat()))
                                }
                            }
                            if (pts.size >= 3) add(pts)
                        }
                    }
                    if (rings.isNotEmpty()) {
                        add(
                            VectorCountry(
                                id = cObj.optString("id"),
                                nameRu = cObj.optString("ru"),
                                continent = cObj.optString("ct"),
                                isIceDominant = cObj.optInt("g", 0) == 1,
                                rings = rings
                            )
                        )
                    }
                }
            }
        } else {
            emptyList()
        }

        val glaciers = parseRingArray(root.optJSONArray("i"))
        val lakes = parseRingArray(root.optJSONArray("l"))

        return WorldVectorData(
            countries = countries,
            glaciers = glaciers,
            lakes = lakes
        )
    }

    private fun parseRingArray(arr: org.json.JSONArray?): List<List<GeoPoint>> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val ringArr = arr.getJSONArray(i)
                val pts = buildList(ringArr.length()) {
                    for (k in 0 until ringArr.length()) {
                        val pt = ringArr.getJSONArray(k)
                        add(GeoPoint(pt.getDouble(0).toFloat(), pt.getDouble(1).toFloat()))
                    }
                }
                if (pts.size >= 3) add(pts)
            }
        }
    }
}
