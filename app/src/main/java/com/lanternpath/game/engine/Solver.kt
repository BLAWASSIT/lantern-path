package com.lanternpath.game.engine

/**
 * Finds a way to finish the line from the player's current path, so a hint can
 * continue from where they are instead of resetting them.
 */
object Solver {

    /**
     * Returns a full solution that starts with [prefix], or null if none exists
     * (or the search ran past [nodeLimit] steps).
     */
    fun complete(level: Level, prefix: List<Int>, nodeLimit: Int = 200_000): List<Int>? {
        if (prefix.isEmpty() || prefix[0] != level.start) return null
        val visited = BooleanArray(level.size)
        for (c in level.walls.indices) if (level.walls[c]) visited[c] = true
        val path = ArrayList<Int>(level.openCount)
        for ((i, c) in prefix.withIndex()) {
            if (i > 0 && !level.canStep(prefix[i - 1], c, visited)) return null
            if (visited[c]) return null
            visited[c] = true
            path.add(c)
        }
        var nodes = 0

        fun dfs(): Boolean {
            if (path.size == level.openCount) return level.arrows[path.last()] == null
            if (++nodes > nodeLimit) return false
            val cur = path.last()
            if (!stillPossible(level, visited, cur)) return false
            val options = level.openNeighbors(cur).filter { level.canStep(cur, it, visited) }
                .sortedBy { o -> level.openNeighbors(o).count { !visited[it] } }
            for (o in options) {
                visited[o] = true
                path.add(o)
                if (dfs()) return true
                path.removeAt(path.size - 1)
                visited[o] = false
            }
            return false
        }

        return if (dfs()) path.toList() else null
    }

    /**
     * Cheap pruning: the cells not yet lit must stay connected to the head, and at most
     * one of them may be a dead end (it would have to be the end of the line).
     */
    private fun stillPossible(level: Level, visited: BooleanArray, head: Int): Boolean {
        var remaining = 0
        var deadEnds = 0
        for (c in 0 until level.size) {
            if (visited[c]) continue
            remaining++
            var free = 0
            for (n in level.openNeighbors(c)) if (!visited[n] || n == head) free++
            if (free == 0) return false
            if (free == 1) deadEnds++
        }
        if (remaining == 0) return true
        if (deadEnds > 1) return false
        // Flood fill from the head over unvisited cells.
        val seen = BooleanArray(level.size)
        val stack = ArrayDeque<Int>()
        stack.add(head)
        seen[head] = true
        var reached = 0
        while (stack.isNotEmpty()) {
            val c = stack.removeLast()
            for (n in level.openNeighbors(c)) {
                if (!seen[n] && !visited[n]) {
                    seen[n] = true
                    reached++
                    stack.add(n)
                }
            }
        }
        return reached == remaining
    }

    /**
     * The path after using a hint: the longest part of the player's path that can still
     * be finished, plus [steps] more correct cells.
     */
    fun hint(level: Level, current: List<Int>, steps: Int = 3): List<Int> {
        val sol = level.solution.toList()
        // Fast path: the player is following the known solution.
        if (current.size <= sol.size && sol.subList(0, current.size) == current) {
            return sol.subList(0, (current.size + steps).coerceAtMost(sol.size))
        }
        // Try the player's path, then a few shorter versions of it, with a time budget.
        val minKeep = (current.size - 6).coerceAtLeast(1)
        var keep = current.size
        while (keep >= minKeep) {
            val full = complete(level, current.subList(0, keep), nodeLimit = 40_000)
            if (full != null) return full.subList(0, (keep + steps).coerceAtMost(full.size))
            keep--
        }
        // Nothing found in time: fall back to the start of the known solution.
        var common = 0
        while (common < current.size && common < sol.size && current[common] == sol[common]) common++
        return sol.subList(0, (common.coerceAtLeast(1) + steps).coerceAtMost(sol.size))
    }
}
