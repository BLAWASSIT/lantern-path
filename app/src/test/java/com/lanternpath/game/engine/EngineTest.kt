package com.lanternpath.game.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {

    @Test
    fun everyCampaignLevelHasAValidSolution() {
        for (n in 1..300) {
            val level = Generator.campaign(n)
            assertTrue("level $n solution invalid", level.isSolved(level.solution.toList()))
            val d = Generator.difficultyFor(n)
            val walls = level.walls.count { it }
            assertTrue("level $n has $walls walls", walls <= d.maxWalls + 3)
            assertTrue("level $n too small", level.openCount >= 6)
        }
    }

    @Test
    fun levelsAreDeterministic() {
        val a = Generator.campaign(42)
        val b = Generator.campaign(42)
        assertEquals(a.solution.toList(), b.solution.toList())
        assertEquals(a.walls.toList(), b.walls.toList())
        assertEquals(a.arrows, b.arrows)
    }

    @Test
    fun dailyPuzzlesAreValidAndDiffer() {
        val d1 = Generator.daily(20261214)
        val d2 = Generator.daily(20261215)
        assertTrue(d1.isSolved(d1.solution.toList()))
        assertTrue(d2.isSolved(d2.solution.toList()))
        assertFalse(d1.solution.contentEquals(d2.solution))
    }

    @Test
    fun arrowsAppearFromLevel16() {
        assertTrue(Generator.campaign(10).arrows.isEmpty())
        assertTrue(Generator.campaign(30).arrows.isNotEmpty())
    }

    @Test
    fun solverCompletesFromStart() {
        for (n in listOf(1, 5, 20, 60, 120, 200)) {
            val level = Generator.campaign(n)
            val full = Solver.complete(level, listOf(level.start))
            assertNotNull("level $n not solved", full)
            assertTrue(level.isSolved(full!!))
        }
    }

    @Test
    fun hintRecoversFromWrongPath() {
        val level = Generator.campaign(30)
        // Walk greedily into a likely dead end, then ask for a hint.
        val path = mutableListOf(level.start)
        val seen = BooleanArray(level.size)
        for (c in level.walls.indices) if (level.walls[c]) seen[c] = true
        seen[level.start] = true
        repeat(6) {
            val next = level.openNeighbors(path.last()).firstOrNull { level.canStep(path.last(), it, seen) }
            if (next != null) { path.add(next); seen[next] = true }
        }
        val hinted = Solver.hint(level, path, steps = 3)
        assertNotNull(Solver.complete(level, hinted))
        assertTrue(hinted.size >= 4)
    }

    @Test
    fun invalidPathsAreRejected() {
        val level = Generator.campaign(5)
        val sol = level.solution.toList()
        assertFalse(level.isSolved(sol.dropLast(1)))
        assertFalse(level.isSolved(sol.reversed()))
    }
}
