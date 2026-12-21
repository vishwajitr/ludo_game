package ludo.engine

import kotlin.test.*

class HexBoardTest {
    private val hex = Board.HEX
    private val idle = listOf(YARD, YARD, YARD, YARD)
    private fun six(vararg first: List<Int>) =
        GameState(Color.entries.mapIndexed { i, c -> Player(c, first.getOrElse(i) { idle }) })

    @Test fun `six players use the hex board, two to four the classic one`() {
        assertEquals(Board.HEX, newGame(defaultColors(6)).board)
        assertEquals(Color.entries, defaultColors(6))
        for (n in 2..4) assertEquals(Board.CLASSIC, newGame(defaultColors(n)).board)
        assertEquals(Board.CLASSIC.colors, defaultColors(4))
        assertFailsWith<IllegalArgumentException> { newGame(Color.entries.take(5)) }
        assertFailsWith<IllegalArgumentException> { newGame(listOf(Color.RED, Color.PURPLE)) }
    }

    @Test fun `every colour walks a full lap and reaches home in exactly 82 steps`() {
        assertEquals(76, hex.lastTrack); assertEquals(82, hex.home)
        for ((pi, c) in Color.entries.withIndex()) {
            var s = six().copy(current = pi)
            s = applyMove(applyRoll(s, 6).state, Move(0, YARD, 0)).state.copy(current = pi, phase = Phase.ROLLING)
            val seen = mutableSetOf<Int>()
            var steps = 0
            while (s.players[pi].tokens[0] != hex.home) {
                val pos = s.players[pi].tokens[0]
                hex.square(c, pos)?.let { seen += it }
                val r = applyRoll(s, 1).state
                s = applyMove(r, legalMoves(r).first { it.from == pos }).state.copy(current = pi, phase = Phase.ROLLING)
                steps++
            }
            assertEquals(82, steps, "$c")
            assertEquals(77, seen.size, "$c visits every square but the one before its start")
            assertFalse((c.start + 77) % 78 in seen)
        }
    }

    @Test fun `home needs an exact roll`() {
        val s = applyRoll(six(listOf(80, YARD, YARD, YARD)), 3).state
        assertTrue(legalMoves(s).isEmpty() || s.current != 0)
        val ok = applyRoll(six(listOf(80, YARD, YARD, YARD)), 2).state
        assertEquals(listOf(Move(0, 80, 82)), legalMoves(ok))
    }

    @Test fun `capture across colours on the hex track`() {
        // orange (seat 5) starts on square 65; red's position 66 lands on that square + 1
        val redPos = 66; val sq = hex.square(Color.RED, redPos)!!
        val orangePos = (sq - Color.ORANGE.start + 78) % 78
        assertFalse(sq in hex.safe)
        val s = six(listOf(redPos - 4, YARD, YARD, YARD), idle, idle, idle, idle, listOf(orangePos, YARD, YARD, YARD))
        val r = applyMove(applyRoll(s, 4).state, Move(0, redPos - 4, redPos))
        assertTrue(r.events.any { it is GameEvent.Captured && it.victim == 5 })
        assertEquals(YARD, r.state.players[5].tokens[0])
    }

    @Test fun `start and star squares of all six colours are safe`() {
        assertEquals(Color.entries.flatMap { listOf(it.start, it.start + 8) }.toSet(), hex.safe)
        // purple's start (52) is red's position 52: no capture there
        val s = six(listOf(48, YARD, YARD, YARD), idle, idle, idle, listOf(0, YARD, YARD, YARD))
        val r = applyMove(applyRoll(s, 4).state, Move(0, 48, 52))
        assertTrue(r.events.none { it is GameEvent.Captured })
        assertEquals(0, r.state.players[4].tokens[0])
    }

    @Test fun `six player save round-trips and old classic saves still load`() {
        val g = newGame(defaultColors(6))
        val seats = List(6) { Seat("P$it", Difficulty.HARD) }
        assertEquals(SavedGame(g, seats), SaveCodec.decode(SaveCodec.encode(SavedGame(g, seats))))
        val bad = SaveCodec.encode(SavedGame(g.copy(players = g.players.mapIndexed { i, p -> if (i == 0) p.copy(tokens = listOf(83, YARD, YARD, YARD)) else p }), seats))
        assertNull(SaveCodec.decode(bad))
        assertNotNull(SaveCodec.decode("v1;0000;0;0;0;ROLLING;;RED:0,-1,-1,-1:0/YELLOW:56,-1,-1,-1:0;Ann:-/Bot:HARD"))
        assertNull(SaveCodec.decode("v1;0000;0;0;0;ROLLING;;RED:0,-1,-1,-1:0/PURPLE:-1,-1,-1,-1:0;Ann:-/Bot:HARD"))
    }

    @Test fun `six bot games of each difficulty finish`() {
        for (d in Difficulty.entries) for (seed in 1L..3L) {
            val bot = botFor(d, kotlin.random.Random(seed))
            val s = simulate(seed, 6, Rules()) { st, m, _ -> bot.choose(st, m) }
            assertEquals(6, s.winners.size)
        }
    }
}
