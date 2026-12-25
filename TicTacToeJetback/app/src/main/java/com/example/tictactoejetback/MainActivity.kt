package com.example.tictactoejetback

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.tictactoejetback.ui.theme.TicTacToeJetbackTheme
import org.json.JSONObject
import androidx.compose.material3.Button
import androidx.compose.ui.unit.dp
import kotlin.collections.set
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalContext

class MainActivity : ComponentActivity() {

    private var nightMode by mutableStateOf(false)
    private fun toggleNightMode() {
        nightMode = !nightMode
    }
    private var playerXComputer by mutableStateOf(false)
    private var playerOComputer by mutableStateOf(false)
    private var boardSize by mutableIntStateOf(3)
    private var board by mutableStateOf(Board(boardSize))
    private var boardHasEnded = false // true once this game is counted in stats
    private var stats: MutableMap<String, Int> = mutableMapOf()

    private val prefs by lazy {
        getSharedPreferences("settings", MODE_PRIVATE)
    }

    var timeText by mutableStateOf("0:00")

    private var elapsedMs = 0L            // time collected before the last pause
    private var startedAt: Long? = null   // null while the timer is stopped
    private var isInForeground = false

    private val handler = Handler(Looper.getMainLooper())

    private val timer = object : Runnable {
        override fun run() {
            updateTimeText()
            // wake up again exactly when the next second begins
            handler.postDelayed(this, 1000 - currentElapsed() % 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        loadSettings()
        setContent {
            TicTacToeJetbackTheme(darkTheme = nightMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Main(
                        nightMode = nightMode,
                        nightModeToggle = ::toggleNightMode,
                        playerXComputer = playerXComputer,
                        playerOComputer = playerOComputer,
                        boardSize = boardSize,
                        boardSizeChange = ::changeBoardSize,
                        boardUndoButton = ::undoMove,
                        changePlayer = ::changePlayer,
                        saveSettingsFunction = ::saveSettings,
                        time = timeText
                    )
                    BoardDisplay(
                        nightMode = nightMode,
                        boardSize = boardSize,
                        getCell = board::getCell,
                        boardSetButton = ::makeMove,
                        gameState = { board.gameState() },
                        resetBoard = ::resetBoard,
                        getWinningLane = board::winningLine
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isInForeground = true
        syncTimer()
    }

    override fun onPause() {
        isInForeground = false
        pauseTimer()
        prefs.edit().putLong("elapsedMs", elapsedMs).apply()
        super.onPause()
    }

    private fun currentElapsed(): Long =
        elapsedMs + (startedAt?.let { SystemClock.elapsedRealtime() - it } ?: 0L)

    private fun updateTimeText() {
        val totalSeconds = currentElapsed() / 1000
        timeText = "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
    }

    private fun startTimer() {
        if (startedAt != null) return
        startedAt = SystemClock.elapsedRealtime()
        handler.post(timer)
    }

    private fun pauseTimer() {
        elapsedMs = currentElapsed()
        startedAt = null
        handler.removeCallbacks(timer)
    }

    private fun resetTimer() {
        pauseTimer()
        elapsedMs = 0L
        boardHasEnded = false
        updateTimeText()
    }

    // Call after anything that changes the board
    private fun syncTimer() {
        updateStats()
        val gameInProgress = board.history.isNotEmpty() && board.gameState().isEmpty()
        if (gameInProgress && isInForeground) startTimer() else pauseTimer()
        updateTimeText()
    }

    fun updateStats() {
        if (board.wonPlayer.isNotEmpty() && !boardHasEnded) {
            boardHasEnded = true

            val totalTime = currentElapsed() / 1000

            stats["Total game time"] = (stats["Total game time"] ?: 0) + totalTime.toInt()

            if (board.wonPlayer == board.computerPlayer) {
                stats["AI wins"] = (stats["AI wins"] ?: 0) + 1
            } else if (board.wonPlayer == "X") {
                stats["Games won with X"] = (stats["Games won with X"] ?: 0) + 1
            } else if (board.wonPlayer == "O"){
                stats["Games won with O"] = (stats["Games won with O"] ?: 0) + 1
            }

            stats["Games Played"] = (stats["Games Played"] ?: 0) + 1
        }
    }

    fun changePlayer(player: Char) {
        if (player == 'X') {
            if (playerXComputer) {
                playerXComputer = false
                board.computerPlayer = ""
            } else {
                playerXComputer = true
                playerOComputer = false
                board.computerPlayer = "X"
            }
        } else {
            if (playerOComputer) {
                playerOComputer = false
                board.computerPlayer = ""
            } else {
                playerOComputer = true
                playerXComputer = false
                board.computerPlayer = "O"
            }
        }
        board.computerMove()
        syncTimer()
        saveSettings()
    }

    fun makeMove(position: Int) {
        board.setCell(position)
        syncTimer()
        saveSettings()
    }

    fun undoMove() {
        board.undo()
        if (board.history.isEmpty()) {
            resetTimer()
        }
        syncTimer()
        saveSettings()
    }

    fun changeBoardSize(size: Int) {
        if (size == board.size) return
        boardSize = size
        resetTimer()
        board.history.clear()
        board.rebuildState(size)
        board.computerMove()
        syncTimer()
        saveSettings()
    }

    fun resetBoard() {
        resetTimer()
        board.history.clear()
        board.rebuildState(board.size)
        board.computerMove()
        syncTimer()
        saveSettings()
    }

    fun loadSettings() {
        nightMode = prefs.getBoolean("night", false)
        playerXComputer = prefs.getBoolean("xComputer", false)
        playerOComputer = prefs.getBoolean("oComputer", false)
        boardSize = prefs.getInt("boardSize", 3)

        elapsedMs = prefs.getLong("elapsedMs", 0L)
        boardHasEnded = prefs.getBoolean("boardHasEnded", false)

        val history = prefs.getString("boardHistory", "")
            ?.split(",")
            ?.filter { it.isNotEmpty() }
            ?.map { it.toInt() }
            ?.toMutableList()
            ?: mutableListOf()

        board = Board(boardSize)
        board.rebuildState(history = history)

        val defaultStats = mapOf(
            "Games won with X" to 0,
            "Games won with O" to 0,
            "Games Played" to 0,
            "AI wins" to 0,
            "Total game time" to 0
        )

        val json = JSONObject(
            prefs.getString(
                "stats",
                JSONObject(defaultStats as Map<*, *>).toString()
            )
        )

        stats.clear()

        json.keys().forEach { key ->
            stats[key] = json.getInt(key)
        }
        board.computerPlayer = when {
            playerXComputer -> "X"
            playerOComputer -> "O"
            else -> ""
        }
        board.computerMove()
        updateTimeText()
    }

    fun saveSettings() {
        prefs.edit()
            .putBoolean("night", nightMode)
            .putBoolean("xComputer", playerXComputer)
            .putBoolean("oComputer", playerOComputer)
            .putInt("boardSize", boardSize)
            .putString("boardHistory", board.history.joinToString(","))
            .putLong("elapsedMs", currentElapsed())
            .putBoolean("boardHasEnded", boardHasEnded)
            .putString("stats", JSONObject(stats as Map<*, *>).toString())
            .apply()
    }
}

@Composable
fun BoardDisplay(
    nightMode: Boolean = false,
    boardSize: Int = 3,
    getCell: (Int) -> String,
    boardSetButton: (Int) -> Unit,
    gameState: () -> String,
    resetBoard: () -> Unit,
    getWinningLane: () -> Pair<Int, Int>?
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        var state = gameState()
        if (state.isNotEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (state == "D") {
                    Text("DRAW!")
                } else {
                    Text("Player $state Won!")
                }

                Button(
                    onClick = { resetBoard() },
                    modifier = Modifier.size(80.dp, 40.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("RESET")
                }
            }
        }
    }
    val textMeasurer = rememberTextMeasurer()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = 16.dp,
                top = 0.dp,
                end = 16.dp,
                bottom = 32.dp
            )
    ) {
        val boxSize = minOf(maxWidth, maxHeight)
        var cellSize = with(LocalDensity.current) {
            boxSize.toPx() / boardSize
        }
        Canvas(
            modifier = Modifier
                .size(boxSize)
                .align(Alignment.BottomEnd)
                .pointerInput(boardSize, cellSize) {
                    detectTapGestures { offset ->
                        val column = (offset.x / cellSize).toInt()
                        val row = (offset.y / cellSize).toInt()

                        val index = row * boardSize + column

                        boardSetButton(index)
                    }
                }
        ) {
            val lineColor = if (nightMode) Color.White else Color.Black

            for (i in 1 until boardSize) {
                val x = i * cellSize

                drawLine(
                    color = lineColor,
                    strokeWidth = 4f,
                    start = Offset(x, 0f),
                    end = Offset(x, cellSize * boardSize)
                )
            }
            for (i in 1 until boardSize) {
                val y = i * cellSize

                drawLine(
                    color = lineColor,
                    strokeWidth = 4f,
                    start = Offset(0f, y),
                    end = Offset(cellSize * boardSize, y)
                )
            }
            for (x in 0 until boardSize) {
                for (y in 0 until boardSize) {
                    val index = x * boardSize + y
                    val text = getCell(index)
                    val style = TextStyle(
                        fontSize = (cellSize * 0.6f).toSp()
                    )
                    val measuredText = textMeasurer.measure(
                        text = text,
                        style = style
                    )
                    val textX = y * cellSize +
                            (cellSize - measuredText.size.width) / 2
                    val textY = x * cellSize +
                            (cellSize - measuredText.size.height) / 2
                    drawText(
                        textLayoutResult = measuredText,
                        topLeft = Offset(textX, textY),
                        color = lineColor
                    )
                }
            }
            val lanes = getWinningLane()
            if (lanes != null) {
                drawLine(
                    color = Color.Blue,
                    strokeWidth = 16f,
                    start = Offset(
                        (lanes.first % boardSize) * cellSize + cellSize / 2,
                        (lanes.first / boardSize) * cellSize + cellSize / 2
                    ),
                    end = Offset(
                        (lanes.second % boardSize) * cellSize + cellSize / 2,
                        (lanes.second / boardSize) * cellSize + cellSize / 2
                    )
                )
            }
        }
    }
}


//@Preview(showBackground = true)
@Composable
fun Main(
    nightMode: Boolean = false,
    nightModeToggle: () -> Unit,
    playerXComputer: Boolean = false,
    playerOComputer: Boolean = false,
    boardSize: Int = 3,
    boardSizeChange: (Int) -> Unit,
    boardUndoButton: () -> Unit,
    changePlayer: (Char) -> Unit = {},
    saveSettingsFunction: () -> Unit,
    time: String = "0:00"
) {
    val buttonSize = 48.dp
    val configuration = LocalConfiguration.current
    val context = LocalContext.current

    val isLandscape =
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    Box (
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .then(
                    if (isLandscape) {
                        Modifier
                            .fillMaxHeight()
                            .widthIn(max = 450.dp)
                    } else {
                        Modifier
                            .wrapContentHeight()
                            .fillMaxWidth()
                    }
                )
                .padding(32.dp)
                .align(
                    if (isLandscape) {
                        Alignment.CenterStart
                    } else {
                        Alignment.TopCenter
                    }
                )
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "TicTacToe")
                Text(text = time, modifier = Modifier.padding(top = 16.dp))

                Button(
                    onClick = {
                        nightModeToggle()
                        saveSettingsFunction()
                    },
                    modifier = Modifier.size(buttonSize),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(if (nightMode) "\uD83C\uDF03" else "☀️")
                }
            }


            Row(
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier.width(buttonSize),
                    contentAlignment = Alignment.TopCenter
                ) {
                    // fr fr the stats do button thing
                    Button(
                        onClick = {
                            val intent = Intent(context, StatsActivity::class.java)
                            context.startActivity(intent)
                        },
                        modifier = Modifier.size(buttonSize),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("📊")
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 12.dp, start = 12.dp, end = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isLandscape) {
                        Spacer(modifier = Modifier.height(60.dp))
                    }
                    Text("${boardSize.toInt()}x${boardSize.toInt()}")

                    Slider(
                        value = boardSize.toFloat(),
                        onValueChange = {
                            boardSizeChange(it.toInt())
                            saveSettingsFunction()
                        },
                        valueRange = 3f..7f,
                        steps = 3
                    )
                }
            }

            if (isLandscape) {
                Spacer(modifier = Modifier.weight(1f))
            } else {
                Spacer(modifier = Modifier.height(24.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            changePlayer('X')
                        },
                        modifier = Modifier.size(buttonSize),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(if (playerXComputer) "🤖" else "👤")
                    }

                    Text(
                        text = "VS",
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    Button(
                        onClick = {
                            changePlayer('O')
                        },
                        modifier = Modifier.size(buttonSize),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(if (playerOComputer) "🤖" else "👤")
                    }
                }

                Button(
                    onClick = {
                        boardUndoButton()
                        saveSettingsFunction()
                    },
                    modifier = Modifier.size(buttonSize),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("↩️")
                }
            }
        }
    }
}

class Board(var size: Int) {
    var cells = mutableStateListOf(*Array(size * size) { "" })
    var history = mutableListOf<Int>()
    var playerO = false
    var computerPlayer = ""
    var wonPlayer by mutableStateOf("")

    fun rebuildState(size: Int = this.size, history: MutableList<Int> = this.history) {
        val moves = history.toList()
        cells.clear()
        repeat(size * size) {
            cells.add("")
        }
        this.history = mutableListOf()
        this.size = size
        playerO = false
        wonPlayer = ""
        moves.forEach {
            setCell(position = it, enableComputer = false)
        }
    }

    fun getCell(position: Int): String {
        val value = if (position >= 0 && position < cells.size) {
            cells[position]
        } else {
            ""
        }
        return value
    }

    fun setCell(position: Int, enableComputer: Boolean = true): Boolean {
        if (cells[position].isNotEmpty() || wonPlayer.isNotEmpty()) {
            return false
        }

        playerO = !playerO

        val player = if (playerO) "X" else "O"

        cells[position] = player
        history.add(position)

        if (hasWon(player)) {
            wonPlayer = player
        } else if (gameState() == "D") {
            wonPlayer = "D"
        } else if (enableComputer) {
            computerMove()
        }

        return true
    }

    fun gameState(): String {
        if (wonPlayer.isNotEmpty()) {
            return wonPlayer
        }

        if (history.size == size * size) {
            return "D"
        }

        return ""
    }

    fun undo() {
        wonPlayer = ""
        if (history.isEmpty()) return

        if (computerPlayer != "" && history.size > 1) {
            history.removeAt(history.lastIndex)
        }

        history.removeAt(history.lastIndex)
        rebuildState()
        computerMove()
    }

    fun hasWon(player: String): Boolean {
        val positions = history.filter { cells[it] == player }.toSet()
        for (row in 0 until size) {
            if ((0 until size).all { row * size + it in positions })
                return true
        }

        for (col in 0 until size) {
            if ((0 until size).all { it * size + col in positions })
                return true
        }

        if ((0 until size).all { it * size + it in positions })
            return true

        if ((0 until size).all { it * size + (size - 1 - it) in positions })
            return true

        return false
    }

    fun computerMove() {
        if (
            wonPlayer.isNotEmpty() ||
            computerPlayer.isEmpty() ||
            (playerO && computerPlayer != "O") ||
            (!playerO && computerPlayer != "X")
        ) return

        val availableMoves = cells.indices.filter { cells[it].isEmpty() }

        if (availableMoves.isNotEmpty()) {
            setCell(availableMoves.random())
        }
    }

    fun winningLine(): Pair<Int, Int>? {
        val player = wonPlayer
        if (player.isEmpty()) return null

        for (row in 0 until size) {
            val positions = (0 until size).map { row * size + it }
            if (positions.all { cells[it] == player }) {
                return Pair(positions.first(), positions.last())
            }
        }

        for (col in 0 until size) {
            val positions = (0 until size).map { it * size + col }
            if (positions.all { cells[it] == player }) {
                return Pair(positions.first(), positions.last())
            }
        }

        val diagonal1 = (0 until size).map { it * size + it }
        if (diagonal1.all { cells[it] == player }) {
            return Pair(diagonal1.first(), diagonal1.last())
        }

        val diagonal2 = (0 until size).map { it * size + (size - 1 - it) }
        if (diagonal2.all { cells[it] == player }) {
            return Pair(diagonal2.first(), diagonal2.last())
        }

        return null
    }
}