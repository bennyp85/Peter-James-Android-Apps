package com.stepstone.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stepstone.core.graph.DelaunayPlanarGraphGenerator
import com.stepstone.core.model.LandmarkIconType
import com.stepstone.core.model.LandmarkNode
import kotlinx.coroutines.flow.first
import java.util.Locale

private val Context.stepStoneDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "stepstone_board_layout"
)

interface LayoutStorage {
    suspend fun loadNodes(): List<LandmarkNode>
    suspend fun saveNodes(nodes: List<LandmarkNode>)
}

/**
 * Persists calibrated bedside landmark layouts offline using Jetpack DataStore Preferences.
 * Zero network permissions or external sockets.
 */
class BoardLayoutRepository(private val context: Context) : LayoutStorage {

    override suspend fun loadNodes(): List<LandmarkNode> {
        val prefs = context.stepStoneDataStore.data.first()
        val raw = prefs[KEY_CALIBRATED_NODES]
        return decodeNodes(raw) ?: DelaunayPlanarGraphGenerator.defaultBedsideNodes()
    }

    override suspend fun saveNodes(nodes: List<LandmarkNode>) {
        val encoded = encodeNodes(nodes)
        context.stepStoneDataStore.edit { prefs ->
            prefs[KEY_CALIBRATED_NODES] = encoded
        }
    }

    companion object {
        private val KEY_CALIBRATED_NODES = stringPreferencesKey("calibrated_landmarks_v1")

        fun encodeNodes(nodes: List<LandmarkNode>): String {
            return nodes.joinToString(separator = ";") { node ->
                val xStr = String.format(Locale.US, "%.4f", node.normX.coerceIn(0.08f, 0.92f))
                val yStr = String.format(Locale.US, "%.4f", node.normY.coerceIn(0.12f, 0.88f))
                "${node.id}|${node.iconType.name}|$xStr|$yStr"
            }
        }

        fun decodeNodes(raw: String?): List<LandmarkNode>? {
            if (raw.isNullOrBlank()) return null
            val parsed = raw.split(";").mapNotNull { entry ->
                val parts = entry.split("|")
                if (parts.size != 4) return@mapNotNull null
                val id = parts[0].trim()
                val icon = runCatching { LandmarkIconType.valueOf(parts[1].trim()) }.getOrNull()
                    ?: return@mapNotNull null
                val x = parts[2].toFloatOrNull()?.coerceIn(0.08f, 0.92f) ?: return@mapNotNull null
                val y = parts[3].toFloatOrNull()?.coerceIn(0.12f, 0.88f) ?: return@mapNotNull null
                if (id.isBlank()) return@mapNotNull null
                LandmarkNode(id = id, iconType = icon, normX = x, normY = y)
            }
            return if (parsed.size in DelaunayPlanarGraphGenerator.MIN_LANDMARKS..DelaunayPlanarGraphGenerator.MAX_LANDMARKS) {
                parsed
            } else {
                null
            }
        }
    }
}
