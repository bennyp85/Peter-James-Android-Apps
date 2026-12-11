package com.webuilt.app.domain.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * Normalized point along a co-op spline pathway.
 * x and y are normalized to [0f, 1f] of the interactive canvas area so paths scale
 * cleanly across 10-inch, 11-inch, and 12.1-inch landscape displays.
 */
data class ConnectionPoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 0.5f
) {
    companion object {
        fun toJson(points: List<ConnectionPoint>): String {
            val array = JSONArray()
            for (pt in points) {
                val obj = JSONObject()
                obj.put("x", pt.x.toDouble())
                obj.put("y", pt.y.toDouble())
                obj.put("p", pt.pressure.coerceIn(0.1f, 1.0f).toDouble())
                array.put(obj)
            }
            return array.toString()
        }

        fun fromJson(json: String): List<ConnectionPoint> {
            if (json.isBlank()) return emptyList()
            return try {
                val array = JSONArray(json)
                buildList(array.length()) {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val x = obj.optDouble("x", Double.NaN).toFloat()
                        val y = obj.optDouble("y", Double.NaN).toFloat()
                        val p = obj.optDouble("p", 0.5).toFloat().coerceIn(0.1f, 1.0f)
                        if (x.isFinite() && y.isFinite()) {
                            add(ConnectionPoint(x = x, y = y, pressure = p))
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
