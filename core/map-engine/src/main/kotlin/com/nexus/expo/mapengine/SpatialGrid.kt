package com.nexus.expo.mapengine

import kotlin.math.floor

/**
 * Uniform grid over scene space. Each cell stores the indices of objects whose bounds overlap it, so a
 * tap only has to test the handful of objects near the finger instead of all ~250.
 */
class SpatialGrid(private val area: SceneRect, private val cell: Float, capacity: Int = 512) {
    private val cols = ((area.width / cell).toInt() + 1).coerceAtLeast(1)
    private val rows = ((area.height / cell).toInt() + 1).coerceAtLeast(1)
    private val cells = Array(cols * rows) { IntArrayList() }
    private var stamps = IntArray(capacity)
    private var stamp = 0

    fun insert(index: Int, bounds: SceneRect) {
        if (index >= stamps.size) stamps = stamps.copyOf(index * 2 + 1)
        for (r in row(bounds.top)..row(bounds.bottom)) {
            for (c in col(bounds.left)..col(bounds.right)) cells[r * cols + c].add(index)
        }
    }

    /** Calls [visit] once for every object stored in the cells covering the square of half-size [radius] around (x, y). */
    fun query(x: Float, y: Float, radius: Float, visit: (Int) -> Unit) {
        stamp++
        for (r in row(y - radius)..row(y + radius)) {
            for (c in col(x - radius)..col(x + radius)) {
                val list = cells[r * cols + c]
                for (k in 0 until list.size) {
                    val v = list[k]
                    if (stamps[v] != stamp) {
                        stamps[v] = stamp
                        visit(v)
                    }
                }
            }
        }
    }

    private fun col(x: Float) = floor((x - area.left) / cell).toInt().coerceIn(0, cols - 1)
    private fun row(y: Float) = floor((y - area.top) / cell).toInt().coerceIn(0, rows - 1)
}

/** Minimal growable int list (avoids boxing in the grid cells). */
class IntArrayList {
    private var data = IntArray(4)
    var size = 0
        private set

    fun add(v: Int) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = v
    }

    operator fun get(i: Int): Int = data[i]
}
