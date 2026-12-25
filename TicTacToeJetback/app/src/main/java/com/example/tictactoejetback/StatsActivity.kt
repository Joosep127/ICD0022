package com.example.tictactoejetback

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.tictactoejetback.ui.theme.TicTacToeJetbackTheme
import org.json.JSONObject
import kotlin.collections.set
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp

class StatsActivity : ComponentActivity() {
    private var nightMode by mutableStateOf(false)
    private var stats: MutableMap<String, Int> = mutableMapOf()
    private val prefs by lazy {
        getSharedPreferences("settings", MODE_PRIVATE)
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
                    Row (modifier = Modifier.fillMaxSize().padding(top = 20.dp)) {
                        Button(
                            onClick = { finish() },
                            modifier = Modifier.size(60.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Back")
                        }
                        val games = stats["Games Played"] ?: 0
                        val totalTime = stats["Total game time"] ?: 0
                        val averageTime = if (games > 0) totalTime / games else 0

                        Column {
                            Text("Games won with X:        ${stats["Games won with X"] ?: 0}")
                            Text("Games won with O:        ${stats["Games won with O"] ?: 0}")
                            Text("Games played:            $games")
                            Text("AI wins:                 ${stats["AI wins"] ?: 0}")
                            Text("Average game time:       $averageTime seconds")

                            Text("")

                            Text("TOTAL PLAYED TIME:       $totalTime seconds")
                        }
                    }
                }
            }
        }
    }
    fun loadSettings() {
        nightMode = prefs.getBoolean("night", false)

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

}