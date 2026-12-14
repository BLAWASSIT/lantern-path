package com.lanternpath.game.engine

import kotlin.random.Random

/** How hard a level is: grid size, how many walls and how many arrows. */
data class Difficulty(
    val width: Int,
    val height: Int,
    val minWalls: Int,
    val maxWalls: Int,
    val arrows: Int,
)

object Generator {

    /** Difficulty for campaign level [level] (1-based). Grows slowly, new rule at level 16. */
    fun difficultyFor(level: Int): Difficulty {
        val l = level.coerceAtLeast(1)
        val width = when {
            l <= 3 -> 3
            l <= 10 -> 4
            l <= 25 -> 5
            l <= 50 -> 6
            l <= 90 -> 7
            else -> 8
        }
        val extraRow = if (l > 3 && l % 3 == 0) 1 else 0
        val height = (width + extraRow + if (l > 120) 1 else 0).coerceAtMost(9)
        val cells = width * height
        val minWalls = if (l <= 2) 0 else (cells / 14).coerceAtLeast(1)
        val maxWalls = minWalls + (cells / 10).coerceAtLeast(1)
        val arrows = if (l < 16) 0 else ((l - 6) / 10).coerceAtMost(5)
        return Difficulty(width, height, minWalls, maxWalls, arrows)
    }

    /** Daily puzzle: a medium-sized level that is the same for everyone on a given date (yyyymmdd). */
    fun daily(dateKey: Int): Level =
        generate(Difficulty(6, 7, 3, 7, 3), seed = 9_000_000_000L + dateKey)

    fun campaign(level: Int): Level = generate(difficultyFor(level), seed = level.toLong() * 7919L + 17L)

    /**
     * Builds a level that always has at least one solution: it draws a random line that
     * covers the grid, turns the cells the line skipped into walls, then marks the start.
     */
    fun generate(d: Difficulty, seed: Long): Level {
        val rnd = Random(seed)
        val size = d.width * d.height
        var best: Pair<BooleanArray, IntArray>? = null

        for (attempt in 0 until 400) {
            val walls = BooleanArray(size)
            val wallTarget = d.minWalls + rnd.nextInt(d.maxWalls - d.minWalls + 1)
            // Pre-place about half of the walls at random, the walk leaves the rest.
            var placed = 0
            while (placed < wallTarget / 2) {
                val c = rnd.nextInt(size)
                if (!walls[c]) { walls[c] = true; placed++ }
            }
            val openCells = (0 until size).filter { !walls[it] }
            val startCell = openCells[rnd.nextInt(openCells.size)]
            val path = walk(d.width, d.height, walls, startCell, rnd)
            val skipped = openCells.size - path.size
            val totalWalls = placed + skipped
            if (totalWalls in d.minWalls..d.maxWalls) {
                val finalWalls = BooleanArray(size) { true }
                for (c in path) finalWalls[c] = false
                return finish(d, finalWalls, path, rnd)
            }
            if (totalWalls <= d.maxWalls + 3 && (best == null || path.size > best.second.size)) {
                val finalWalls = BooleanArray(size) { true }
                for (c in path) finalWalls[c] = false
                best = finalWalls to path
            }
        }
        val (walls, path) = best ?: run {
            // Last resort: a snake through the whole grid always works.
            val p = IntArray(size) { i ->
                val r = i / d.width
                val c = i % d.width
                r * d.width + if (r % 2 == 0) c else d.width - 1 - c
            }
            BooleanArray(size) to p
        }
        return finish(d, walls, path, rnd)
    }

    private fun finish(d: Difficulty, walls: BooleanArray, path: IntArray, rnd: Random): Level {
        val arrows = HashMap<Int, Dir>()
        if (d.arrows > 0 && path.size > 4) {
            // Arrows sit on cells of the known solution, pointing where it goes next.
            val candidates = (1 until path.size - 1).shuffled(rnd).take(d.arrows)
            for (i in candidates) {
                arrows[path[i]] = Dir.between(path[i], path[i + 1], d.width)!!
            }
        }
        return Level(d.width, d.height, walls, path[0], arrows, path)
    }

    /**
     * A randomized Warnsdorff walk: always move to the neighbor with the fewest onward
     * moves (ties and a little noise broken at random). It covers most grids completely.
     */
    private fun walk(w: Int, h: Int, walls: BooleanArray, start: Int, rnd: Random): IntArray {
        val size = w * h
        val visited = walls.copyOf()
        val path = ArrayList<Int>(size)
        var cur = start
        visited[cur] = true
        path.add(cur)
        while (true) {
            val options = neighbors(cur, w, h).filter { !visited[it] }
            if (options.isEmpty()) break
            val next = if (rnd.nextInt(100) < 8) {
                options[rnd.nextInt(options.size)]
            } else {
                val scored = options.map { o -> o to neighbors(o, w, h).count { !visited[it] } }
                val min = scored.minOf { it.second }
                val ties = scored.filter { it.second == min }
                ties[rnd.nextInt(ties.size)].first
            }
            visited[next] = true
            path.add(next)
            cur = next
        }
        return path.toIntArray()
    }

    private fun neighbors(cell: Int, w: Int, h: Int): List<Int> {
        val r = cell / w
        val c = cell % w
        val out = ArrayList<Int>(4)
        if (r > 0) out.add(cell - w)
        if (c < w - 1) out.add(cell + 1)
        if (r < h - 1) out.add(cell + w)
        if (c > 0) out.add(cell - 1)
        return out
    }
}
