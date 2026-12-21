package ludo.engine

/** Seats go clockwise; each color starts 13 squares after the previous one. PURPLE and ORANGE only play on the 6-player board. */
enum class Color { RED, GREEN, YELLOW, BLUE, PURPLE, ORANGE;
    val start: Int get() = ordinal * 13
}

/** ANIMATING is set by the UI layer while events play; the engine never produces it. */
enum class Phase { ROLLING, CHOOSING_MOVE, ANIMATING, GAME_OVER }

/*
 * A token's position is its progress along its own lap:
 *  -1 = yard, 0..lastTrack = main track (0 is the color's start square),
 *  then 5 home-column squares, then home. On the classic board that is 0..50, 51..55, 56.
 * Main-track square trackLen-1 (the one just before start) is never used by that color.
 */
const val YARD = -1

/** Classic 4-arm cross (52 squares) or the 6-arm hexagon (78 squares). Every arm adds 13 track squares. */
enum class Board(val trackLen: Int) {
    CLASSIC(52), HEX(78);
    val lastTrack: Int get() = trackLen - 2
    val home: Int get() = trackLen + 4
    val colors: List<Color> get() = Color.entries.take(trackLen / 13)
    /** Each color's start square and the star 8 squares further on. */
    val safe: Set<Int> by lazy { colors.flatMap { listOf(it.start, it.start + 8) }.toSet() }

    /** Absolute main-track square (0 until trackLen) for a position, or null in yard / home column / home. */
    fun square(color: Color, pos: Int): Int? = if (pos in 0..lastTrack) (color.start + pos) % trackLen else null

    companion object { fun forPlayers(n: Int) = if (n > 4) HEX else CLASSIC }
}

// Classic-board shorthands (kept for the 2-4 player code paths and tests).
const val LAST_TRACK = 50
const val HOME = 56
const val TRACK_LEN = 52
val SAFE_SQUARES: Set<Int> get() = Board.CLASSIC.safe
fun absSquare(color: Color, pos: Int): Int? = Board.CLASSIC.square(color, pos)

data class Rules(
    val blockades: Boolean = false,
    val mustCaptureToEnterHome: Boolean = false,
    val startWithOneOut: Boolean = false,
    val oneOrSixToLeave: Boolean = false,
    val anyRollToLeave: Boolean = false, // any dice value takes a token out of the yard
)

data class Player(val color: Color, val tokens: List<Int>, val hasCaptured: Boolean = false)

data class GameState(
    val players: List<Player>,
    val current: Int = 0,
    val dice: Int = 0,
    val consecutiveSixes: Int = 0,
    val phase: Phase = Phase.ROLLING,
    val winners: List<Int> = emptyList(),
    val rules: Rules = Rules(),
) {
    /** Players are never removed, so the board follows from the seat count. */
    val board: Board get() = Board.forPlayers(players.size)
    fun finished(player: Int) = players[player].tokens.all { it == board.home }
}

/** Move of the current player's token [token] from position [from] to [to]. */
data class Move(val token: Int, val from: Int, val to: Int)

enum class ForfeitReason { NO_LEGAL_MOVE, TRIPLE_SIX }

sealed interface GameEvent {
    data class Rolled(val player: Int, val value: Int) : GameEvent
    data class Moved(val player: Int, val token: Int, val from: Int, val to: Int) : GameEvent
    data class Captured(val by: Int, val victim: Int, val token: Int, val square: Int) : GameEvent
    data class ReachedHome(val player: Int, val token: Int) : GameEvent
    data class ExtraTurn(val player: Int) : GameEvent
    data class TurnForfeited(val player: Int, val reason: ForfeitReason) : GameEvent
    data class PlayerFinished(val player: Int, val rank: Int) : GameEvent
    data class GameOver(val ranking: List<Int>) : GameEvent
}

data class MoveResult(val state: GameState, val events: List<GameEvent>)

fun defaultColors(n: Int): List<Color> = when (n) {
    2 -> listOf(Color.RED, Color.YELLOW)
    3 -> listOf(Color.RED, Color.GREEN, Color.YELLOW)
    else -> Board.forPlayers(n).colors
}

fun newGame(colors: List<Color>, rules: Rules = Rules()): GameState {
    require((colors.size in 2..4 || colors.size == 6) && colors.distinct().size == colors.size)
    require(colors.all { it in Board.forPlayers(colors.size).colors })
    val first = if (rules.startWithOneOut) 0 else YARD
    return GameState(colors.map { Player(it, listOf(first, YARD, YARD, YARD)) }, rules = rules)
}
