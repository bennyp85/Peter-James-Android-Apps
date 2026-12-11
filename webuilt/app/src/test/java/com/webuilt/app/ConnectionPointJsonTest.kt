package com.webuilt.app

import com.webuilt.app.domain.model.ConnectionPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionPointJsonTest {

    @Test
    fun serializesAndDeserializesRoundTrip() {
        val points = listOf(
            ConnectionPoint(0.12f, 0.25f, 0.35f),
            ConnectionPoint(0.50f, 0.48f, 0.72f),
            ConnectionPoint(0.88f, 0.76f, 0.95f)
        )
        val json = ConnectionPoint.toJson(points)
        val decoded = ConnectionPoint.fromJson(json)
        assertEquals(points.size, decoded.size)
        for (i in points.indices) {
            assertEquals(points[i].x, decoded[i].x, 0.0001f)
            assertEquals(points[i].y, decoded[i].y, 0.0001f)
            assertEquals(points[i].pressure, decoded[i].pressure, 0.0001f)
        }
    }

    @Test
    fun handlesBlankAndMalformedJsonSafely() {
        assertTrue(ConnectionPoint.fromJson("").isEmpty())
        assertTrue(ConnectionPoint.fromJson("{not-an-array}").isEmpty())
    }
}
