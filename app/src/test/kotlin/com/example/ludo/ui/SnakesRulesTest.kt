package com.example.ludo.ui

import kotlin.test.*

class SnakesRulesTest {
    @Test fun `board snakes from bottom-left and covers every cell once`() {
        assertEquals(9 to 0, SnakesRules.cell(1))
        assertEquals(9 to 9, SnakesRules.cell(10))
        assertEquals(8 to 9, SnakesRules.cell(11))
        assertEquals(0 to 0, SnakesRules.cell(100))
        assertEquals(100, (1..100).map(SnakesRules::cell).toSet().size)
    }

    @Test fun `exact roll to finish, jumps never chain`() {
        assertEquals(100, SnakesRules.walk(97, 3))
        assertEquals(97, SnakesRules.walk(97, 4))
        assertEquals(22, SnakesRules.jump(3))
        assertEquals(6, SnakesRules.jump(16))
        SnakesRules.jumps.values.forEach { assertFalse(it in SnakesRules.jumps, "$it chains") }
    }

    @Test fun `winner first, then by distance`() {
        assertEquals(listOf(2, 0, 3, 1), SnakesRules.ranking(listOf(60, 5, 100, 40), winner = 2))
    }
}
