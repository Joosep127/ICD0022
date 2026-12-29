package com.example.androidgpssportsmap

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import androidx.appcompat.app.AppCompatActivity
import com.example.androidgpssportsmap.model.SessionType
import org.json.JSONArray

class SessionPopup : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_edit_session)
        val bundle = intent.extras
        var sessionTypesJSON = JSONArray(bundle!!.getString("sessionTypes")!!)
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
        val fastPaceInput = findViewById<EditText>(R.id.fast_pace_input)
        val slowPaceInput = findViewById<EditText>(R.id.slow_pace_input)

        val sessionSpinner = findViewById<Spinner>(R.id.activity_spinner)
        if (sessionSpinner != null) {
            val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, sessionTypes)
            sessionSpinner.adapter = adapter

            sessionSpinner.onItemSelectedListener = object :
                AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>,
                                            view: View, position: Int, id: Long) {
                    nameInput.setText(sessionTypes[position].name)
                    fastPaceInput.setText(sessionTypes[position].fastPaceSecondsPerKilometer)
                    slowPaceInput.setText(sessionTypes[position].slowPaceSecondsPerKilometer)
                }

                override fun onNothingSelected(parent: AdapterView<*>) {
                    // write code to perform some action
                }
            }
        }
    }
}