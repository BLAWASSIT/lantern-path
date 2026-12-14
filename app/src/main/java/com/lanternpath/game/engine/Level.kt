package com.lanternpath.game.engine

/** Directions a path can move in, on a grid of rows and columns. */
enum class Dir(val dr: Int, val dc: Int) {
    UP(-1, 0), RIGHT(0, 1), DOWN(1, 0), LEFT(0, -1);

    companion object {
        fun between(from: Int, to: Int, width: Int): Dir? {
            val dr = to / width - from / width
            val dc = to % width - from % width
            return entries.firstOrNull { it.dr == dr && it.dc == dc }
        }
    }
}

/**
 * One puzzle. Cells are numbered row * width + col.
 * The player draws one line from [start] through every open cell exactly once.
 * A cell with an arrow must be left in the arrow's direction.
 */
class Level(
    val width: Int,
    val height: Int,
    val walls: BooleanArray,
    val start: Int,
    val arrows: Map<Int, Dir>,
    /** One known full solution, used for hints when the solver gives up. */
    val solution: IntArray,
) {
    val size: Int get() = width * height
    val openCount: Int = walls.count { !it }

    fun row(cell: Int) = cell / width
    fun col(cell: Int) = cell % width
    fun isOpen(cell: Int) = cell in 0 until size && !walls[cell]

    fun neighbor(cell: Int, dir: Dir): Int {
        val r = row(cell) + dir.dr
        val c = col(cell) + dir.dc
        if (r !in 0 until height || c !in 0 until width) return -1
        return r * width + c
    }

    fun openNeighbors(cell: Int): List<Int> =
        Dir.entries.map { neighbor(cell, it) }.filter { it >= 0 && !walls[it] }

    fun isAdjacent(a: Int, b: Int): Boolean = Dir.between(a, b, width) != null

    /** Whether the line may step from [from] to [to] given the cells already [visited]. */
    fun canStep(from: Int, to: Int, visited: BooleanArray): Boolean {
        if (!isOpen(to) || visited[to]) return false
        val d = Dir.between(from, to, width) ?: return false
        val arrow = arrows[from]
        return arrow == null || arrow == d
    }

    /** Whether [path] is a complete, valid answer. */
    fun isSolved(path: List<Int>): Boolean {
        if (path.size != openCount || path.firstOrNull() != start) return false
        val seen = BooleanArray(size)
        seen[start] = true
        for (i in 1 until path.size) {
            if (!canStep(path[i - 1], path[i], seen)) return false
            seen[path[i]] = true
        }
        // An arrow on the last cell would point nowhere: it must not end the line.
        return arrows[path.last()] == null
    }
}
