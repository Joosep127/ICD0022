package com.example.tictactoexml

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject

class StatsActivity : AppCompatActivity() {

    private val prefs by lazy {
        getSharedPreferences("settings", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_stats)

        val backButton = findViewById<Button>(R.id.back_button)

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

        val stats = mutableMapOf<String, Int>()

        json.keys().forEach { key ->
            stats[key] = json.getInt(key)
        }

        val games = stats["Games Played"] ?: 0
        val totalTime = stats["Total game time"] ?: 0
        val averageTime = if (games > 0) totalTime / games else 0

        val labels = findViewById<TextView>(R.id.stats_labels)
        val values = findViewById<TextView>(R.id.stats_values)

        labels.text = """
            Games won with X:
            Games won with O:
            Games played:
            AI wins:
            Average game time:
            Board clicked:
            
            TOTAL PLAYED TIME:
        """.trimIndent()

        values.text = """
            ${stats["Games won with X"] ?: 0}
            ${stats["Games won with O"] ?: 0}
            $games
            ${stats["AI wins"] ?: 0}
            $averageTime seconds
            ${stats["Board Clicked"] ?: 0}
            
            ${stats["Total game time"] ?: 0} seconds
        """.trimIndent()

        backButton.setOnClickListener {
            finish()
        }
    }
}