package com.example.androidgpssportsmap

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.androidgpssportsmap.model.SessionType
import com.example.androidgpssportsmap.utils.startSession
import kotlinx.coroutines.launch
import org.json.JSONArray

class SessionPopup : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_edit_session)
        val bundle = intent.extras
        var sessionTypesJSON = JSONArray(bundle!!.getString("sessionTypes")!!)
        var isNew = bundle!!.getString("isNew")!! == "true"
        val sessionTypes = mutableListOf<SessionType>()
        for (i in 0 until sessionTypesJSON.length()) {
            val item = sessionTypesJSON.getJSONObject(i)
            sessionTypes.add(
                SessionType(
                    id = item.getInt("id"),
                    movementType = item.getString("movementType"),
                    name = item.getString("name"),
                    fastPaceSecondsPerKilometer = item.getInt("fastPaceSecondsPerKilometer"),
                    slowPaceSecondsPerKilometer = item.getInt("slowPaceSecondsPerKilometer")
                )
            )
        }

        val cancelButton = findViewById<Button>(R.id.cancel_button)
        cancelButton.setOnClickListener {
            onBackPressed()
        }

        val nameInput = findViewById<EditText>(R.id.session_name_input)
        val fastMinuteInput = findViewById<EditText>(R.id.fast_pace_minutes)
        val fastSecondInput = findViewById<EditText>(R.id.fast_pace_seconds)
        val slowMinuteInput = findViewById<EditText>(R.id.slow_pace_minutes)
        val slowSecondInput = findViewById<EditText>(R.id.slow_pace_seconds)
        var sessionTypeId = -1

        val sessionSpinner = findViewById<Spinner>(R.id.activity_spinner)
        if (sessionSpinner != null) {
            val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, sessionTypes)
            sessionSpinner.adapter = adapter

            sessionSpinner.onItemSelectedListener = object :
                AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>,
                                            view: View, position: Int, id: Long) {
                    sessionTypeId = sessionTypes[position].id
                    nameInput.setText(sessionTypes[position].name)
                    fastMinuteInput.setText((sessionTypes[position].fastPaceSecondsPerKilometer/60).toString())
                    fastSecondInput.setText((sessionTypes[position].fastPaceSecondsPerKilometer%60).toString())
                    slowMinuteInput.setText((sessionTypes[position].slowPaceSecondsPerKilometer/60).toString())
                    slowSecondInput.setText((sessionTypes[position].slowPaceSecondsPerKilometer%60).toString())
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {
                    TODO("Will not Implement")
                }
            }
        }
        val saveButton = findViewById<Button>(R.id.save_button)
        saveButton.setOnClickListener {
            Log.d("SUPERSECRET", "Save button clicked")

            if (isNew) {
                Log.d("SUPERSECRET", "isNew = true")

                lifecycleScope.launch {
                    Log.d("SUPERSECRET", "Coroutine started")

                    val res = startSession(
                        name = nameInput.text.toString(),
                        sessionTypeId = sessionTypeId,
                        fpace = Integer.parseInt(fastMinuteInput.text.toString()) * 60 +
                                Integer.parseInt(fastSecondInput.text.toString()),
                        space = Integer.parseInt(slowMinuteInput.text.toString()) * 60 +
                                Integer.parseInt(slowSecondInput.text.toString())
                    )

                    Log.d("SUPERSECRET", res.toString())
                    Log.d("SUPERSECRET", "Coroutine Continued")
                    onBackPressed()
                }
            } else {
                Log.d("SUPERSECRET", "isNew = false")
            }
        }
    }
}