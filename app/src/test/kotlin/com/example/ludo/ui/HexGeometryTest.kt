package com.example.ludo.ui

import ludo.engine.*
import kotlin.math.hypot
import kotlin.test.*

class HexGeometryTest {
    private fun dist(a: P, b: P) = hypot(a.x - b.x, a.y - b.y)

    @Test fun `track is a closed loop of 78 distinct squares one step apart`() {
        val t = HexGeometry.track.map { it.center }
        assertEquals(Board.HEX.trackLen, t.size)
        for (i in t.indices) {
            val d = dist(t[i], t[(i + 1) % t.size])
            assertTrue(d in .99f..1.5f, "step $i is $d") // 1 along an arm, about 1.4 across a hexagon corner
            for (j in t.indices) if (j != i) assertTrue(dist(t[i], t[j]) > .9f, "$i overlaps $j")
        }
    }

    @Test fun `each home column leads from the colour's last square into the centre`() {
        for (c in Board.HEX.colors) {
            val last = HexGeometry.tokenPoint(c, Board.HEX.lastTrack, 0)
            val col = (Board.HEX.lastTrack + 1 until Board.HEX.home).map { HexGeometry.tokenPoint(c, it, 0) }
            assertEquals(1f, dist(last, col.first()), .01f)
            col.zipWithNext().forEach { (a, b) -> assertEquals(1f, dist(a, b), .01f) }
            assertEquals(HexGeometry.arrowCell(c).center, last)
        }
    }

    @Test fun `everything fits on the board and yards keep clear of the track`() {
        val all = HexGeometry.track.map { it.center } + Board.HEX.colors.flatMap { c -> (0..3).map { HexGeometry.yardSlot(c, it) } }
        all.forEach { assertTrue(it.x in .5f..HexGeometry.W - .5f && it.y in .5f..HexGeometry.H - .5f, "$it") }
        for (c in Board.HEX.colors) for (i in 0..3) for (sq in HexGeometry.track)
            assertTrue(dist(HexGeometry.yardSlot(c, i), sq.center) > 1.2f)
    }
}
