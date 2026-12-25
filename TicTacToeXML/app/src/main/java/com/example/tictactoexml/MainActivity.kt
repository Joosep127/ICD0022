package com.example.tictactoexml

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.SeekBar
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.size
import org.json.JSONObject


class MainActivity : AppCompatActivity() {

    private var nightMode = false
    private var playerXComputer = false
    private var playerOComputer = false
    private var boardSize = 3
    private var cellSize = 0
    private var board = Board(boardSize)
    private var boardTime = System.currentTimeMillis()
    private var boardHasEnded = false
    private var stats: MutableMap<String, Int> = mutableMapOf()
    private var line: WinningLineView? = null

    private val prefs by lazy {
        getSharedPreferences("settings", MODE_PRIVATE)
    }

    private val handler = Handler(Looper.getMainLooper())


    private val timer = object : Runnable {
        override fun run() {
            if (!boardHasEnded) {
                handler.postDelayed(this, 1000)
            }
            var timeText = findViewById<TextView>(R.id.time_text)
            var totalTime = (System.currentTimeMillis()-boardTime)/1000
            var minutes = (totalTime/60).toInt()
            var seconds = (totalTime%60).toInt()
            timeText.text = "%d:%02d".format(minutes, seconds)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val mainPage = findViewById<View>(R.id.stats_page)
        val backButton = findViewById<Button>(R.id.stats_button)
        /*
        onSettings = savedInstanceState?.getBoolean("onSettings") ?: false
        val settingsPage = findViewById<View>(R.id.settings_page)
        val settingsButton = findViewById<Button>(R.id.settings_button)
        settingsButton.setOnClickListener {
            mainPage.visibility = View.GONE
            settingsPage.visibility = View.VISIBLE
            onSettings = true
        }*/

        backButton.setOnClickListener {
            startActivity(Intent(this, StatsActivity::class.java))
        }

        loadSettings()
        applyNightMode()

        board.computerPlayer = when {
            playerXComputer -> "X"
            playerOComputer -> "O"
            else -> ""
        }

        val night = findViewById<Button>(R.id.night_mode)
        val x = findViewById<Button>(R.id.player_x)
        val o = findViewById<Button>(R.id.player_o)
        val undoButton = findViewById<Button>(R.id.undo)
        val restartButton = findViewById<Button>(R.id.restart_button)

        updateUI(night, x, o)

        night.setOnClickListener {
            nightMode = !nightMode
            saveSettings()
            applyNightMode()
        }

        restartButton.setOnClickListener {
            board.history.clear()
            board.rebuildState()
            boardHasEnded = false
            boardTime = System.currentTimeMillis()
            handler.removeCallbacks(timer)
            handler.post(timer)
            drawBoard(board)
            saveSettings()
        }

        x.setOnClickListener {
            changePlayer('X')
            board.computerPlayer = when {
                playerXComputer -> "X"
                playerOComputer -> "O"
                else -> ""
            }
            board.computerMove()
            drawBoard(board)
            saveSettings()
            updateUI(night, x, o)
        }

        o.setOnClickListener {
            changePlayer('O')
            board.computerPlayer = when {
                playerXComputer -> "X"
                playerOComputer -> "O"
                else -> ""
            }
            board.computerMove()
            drawBoard(board)
            saveSettings()
            updateUI(night, x, o)
        }

        undoButton.setOnClickListener {
            board.undo()
            drawBoard(board)
            saveSettings()
        }
        val boardSizeSlider = findViewById<SeekBar>(R.id.board_size)
        val boardSizeText = findViewById<TextView>(R.id.board_size_text)

        boardSizeSlider.progress = boardSize
        boardSizeText.text = "${boardSize}x$boardSize"

        boardSizeSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {

            override fun onProgressChanged(
                seekBar: SeekBar?,
                progress: Int,
                fromUser: Boolean
            ) {
                if (fromUser) {
                    boardSize = progress
                    board = Board(boardSize)
                    board.computerPlayer = when {
                        playerXComputer -> "X"
                        playerOComputer -> "O"
                        else -> ""
                    }
                    board.computerMove()

                    boardSizeText.text = "${boardSize}x$boardSize"

                    saveSettings()
                    drawBoard(board)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
        handler.post(timer)
        drawBoard(board)
    }

    private fun loadSettings() {
        nightMode = prefs.getBoolean("night", false)
        playerXComputer = prefs.getBoolean("xComputer", false)
        playerOComputer = prefs.getBoolean("oComputer", false)
        boardSize = prefs.getInt("boardSize", 3)

        boardTime = prefs.getLong("boardTime", System.currentTimeMillis())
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
            "Total game time" to 0,
            "Board Clicked" to 0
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
    }

    private fun saveSettings() {
        if (boardSize != board.size) {
            board = Board(boardSize)
            board.computerPlayer = when {
                playerXComputer -> "X"
                playerOComputer -> "O"
                else -> ""
            }
        }
        prefs.edit()
            .putBoolean("night", nightMode)
            .putBoolean("xComputer", playerXComputer)
            .putBoolean("oComputer", playerOComputer)
            .putInt("boardSize", boardSize)
            .putString("boardHistory", board.history.joinToString(","))
            .putLong("boardTime", boardTime)
            .putBoolean("boardHasEnded", boardHasEnded)
            .putString("stats", JSONObject(stats as Map<*, *>).toString())
            .apply()
    }

    private fun applyNightMode() {
        AppCompatDelegate.setDefaultNightMode(
            if (nightMode)
                AppCompatDelegate.MODE_NIGHT_YES
            else
                AppCompatDelegate.MODE_NIGHT_NO
        )
    }

    private fun changePlayer(player: Char) {
        if (player == 'X') {
            if (playerXComputer) playerXComputer = false
            else {
                playerXComputer = true
                playerOComputer = false
            }
        } else {
            if (playerOComputer) playerOComputer = false
            else {
                playerOComputer = true
                playerXComputer = false
            }
        }
    }

    private fun updateUI(night: Button, x: Button, o: Button) {
        night.text = if (nightMode) "🌙" else "☀️"
        x.text = if (playerXComputer) "🤖" else "👱"
        o.text = if (playerOComputer) "🤖" else "👱"
    }

    private fun indexToCoordinates(
        index: Int,
        cellWidth: Float,
        horizontalSpacing: Float,
        firstCellCenterX: Float,
        cellHeight: Float,
        verticalSpacing: Float,
        firstCellCenterY: Float
    ): Pair<Float, Float> {
        val size = board.size
        val column = index % size
        val row = index / size

        return Pair(
            firstCellCenterX + column * horizontalSpacing,
            firstCellCenterY + row * verticalSpacing
        )
    }

    private fun drawBoard(board: Board) {
        val boardView = findViewById<TableLayout>(R.id.boardSection)
        val restartButton = findViewById<Button>(R.id.restart_button)
        val boardContiner = findViewById<FrameLayout>(R.id.boardContainer)
        var wonText = findViewById<TextView>(R.id.won_text)

        if (board.wonPlayer != "") {
            wonText.visibility = View.VISIBLE
            restartButton.visibility = View.VISIBLE
            wonText.text = "Player ${board.wonPlayer} Won"
        } else if (board.history.size == (board.size*board.size)) {
            wonText.visibility = View.VISIBLE
            restartButton.visibility = View.VISIBLE
            wonText.text = "DRAW!"
        } else {
            if (line != null) {
                boardContiner.removeView(line);
                line = null;
            }
            wonText.visibility = View.GONE
            restartButton.visibility = View.GONE
        }

        if (boardView.childCount != board.size) {
            boardView.removeAllViews()

            boardView.post {
                boardView.gravity = Gravity.CENTER
                cellSize = minOf(boardView.width, boardView.height) / board.size
                for (row in 0 until board.size) {
                    val rowView = TableRow(this)
                    rowView.gravity = Gravity.CENTER_HORIZONTAL

                    for (col in 0 until board.size) {
                        val position = row * board.size + col

                        rowView.addView(Button(this).apply {
                            layoutParams = TableRow.LayoutParams(cellSize, cellSize)
                            setPadding(0, 0, 0, 0)
                            minWidth = 0
                            minHeight = 0
                            setOnClickListener {
                                stats["Board Clicked"] = (stats["Board Clicked"] ?: 0) + 1
                                if (board.history.isEmpty()) {
                                    boardHasEnded = false
                                    boardTime = System.currentTimeMillis()
                                    handler.removeCallbacks(timer)
                                    handler.post(timer)
                                }
                                if (board.setCell(position)) {
                                    saveSettings()
                                    drawBoard(board)
                                }
                            }
                        })
                    }
                    boardView.addView(rowView)
                }
                boardView.post { drawBoard(board) }
            }
        } else {
            for (row in 0 until board.size) {
                val rowView = boardView.getChildAt(row) as TableRow
                for (col in 0 until board.size) {
                    val position = row * board.size + col
                    (rowView.getChildAt(col) as Button).text = board.cells[position]
                }
            }
        }
        if (board.wonPlayer != "" && line == null && boardView.size == board.size) {
            val winningIndexes = board.winningLine()

            if (winningIndexes != null) {
                val firstRow = boardView.getChildAt(0) as TableRow
                val firstButton = firstRow.getChildAt(0)
                val nextButton = firstRow.getChildAt(1)

                val firstCellCenterX = boardView.left + firstButton.left + firstButton.width / 2f
                val firstCellCenterY = boardView.top + firstButton.top + firstButton.height / 2f
                val horizontalSpacing = nextButton.left - firstButton.left.toFloat()

                val winningCoordinates = Pair(
                    indexToCoordinates(
                        winningIndexes.first,
                        cellSize.toFloat(),
                        horizontalSpacing,
                        firstCellCenterX,
                        cellSize.toFloat(),
                        cellSize.toFloat(),
                        firstCellCenterY
                    ),
                    indexToCoordinates(
                        winningIndexes.second,
                        cellSize.toFloat(),
                        horizontalSpacing,
                        firstCellCenterX,
                        cellSize.toFloat(),
                        cellSize.toFloat(),
                        firstCellCenterY
                    )
                )

                line = WinningLineView(
                    boardView.context,
                    winningCoordinates.first.first,
                    winningCoordinates.first.second,
                    winningCoordinates.second.first,
                    winningCoordinates.second.second
                )

                line?.layoutParams = TableLayout.LayoutParams(
                    boardView.width,
                    boardView.height
                )

                boardContiner.addView(line)
            }
        }
    }
}

class Board(var size: Int) {
    var cells = Array(size * size) { "" }
    var history = mutableListOf<Int>()
    var playerO = false
    var computerPlayer = ""
    var wonPlayer = ""

    fun rebuildState(size: Int = this.size, history: MutableList<Int> = this.history) {
        val moves = history.toList()
        cells = Array(size * size) { "" }
        this.history = mutableListOf()
        this.size = size
        playerO = false
        wonPlayer = ""
        moves.forEach {
            setCell(position = it, enableComputer = false)
        }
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
        } else if (enableComputer) {
            computerMove()
        }


        return true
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
class WinningLineView(
    context: Context?,
    private val startX: Float,
    private val startY: Float,
    private val endX: Float,
    private val endY: Float
) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.RED
        strokeWidth = 10f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        canvas.drawLine(
            startX,
            startY,
            endX,
            endY,
            paint
        )
    }
}
