package com.webuilt.app.domain.model

/**
 * Coordinates in the ergonomic 4x3 Safe Bubble grid (x: 0..3, y: 0..2).
 */
data class GridCell(
    val x: Int,
    val y: Int
) {
    init {
        require(x in 0..3) { "gridX must be in 0..3, got $x" }
        require(y in 0..2) { "gridY must be in 0..2, got $y" }
    }

    companion object {
        const val COLUMNS = 4
        const val ROWS = 3

        val ALL_CELLS: List<GridCell> = buildList {
            for (y in 0 until ROWS) {
                for (x in 0 until COLUMNS) {
                    add(GridCell(x, y))
                }
            }
        }
    }
}

/**
 * Six bedside-relevant high-contrast Safe Bubble anchors within 2 meters of the bed.
 */
enum class SafeBubbleIcon(
    val storageKey: String,
    val displayLabel: String,
    val dialogueCue: String
) {
    BED(
        storageKey = "BED",
        displayLabel = "Your Bed",
        dialogueCue = "Here is your comfortable bed right where you are resting."
    ),
    WINDOW(
        storageKey = "WINDOW",
        displayLabel = "Window View",
        dialogueCue = "Look toward the window—can you see the light outside?"
    ),
    WATER_JUG(
        storageKey = "WATER_JUG",
        displayLabel = "Water Jug",
        dialogueCue = "Your water jug is right beside you whenever you feel thirsty."
    ),
    CURTAIN(
        storageKey = "CURTAIN",
        displayLabel = "Privacy Curtain",
        dialogueCue = "This is your bedside curtain keeping your space calm and private."
    ),
    FAMILY(
        storageKey = "FAMILY",
        displayLabel = "Family Photo",
        dialogueCue = "Your loved ones are right here beside you on the nightstand."
    ),
    CLOCK(
        storageKey = "CLOCK",
        displayLabel = "Wall Clock",
        dialogueCue = "There is the clock on the wall helping us keep track of the day."
    );

    companion object {
        fun fromStorageKey(key: String?): SafeBubbleIcon? {
            if (key == null) return null
            return entries.firstOrNull { it.storageKey == key }
        }
    }
}
