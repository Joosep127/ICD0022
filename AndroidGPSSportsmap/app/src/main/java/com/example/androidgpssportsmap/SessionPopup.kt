package com.example.androidgpssportsmap

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.ArrayAdapter
import androidx.core.graphics.ColorUtils
import android.widget.Button
import android.widget.Spinner
import androidx.appcompat.app.AppCompatActivity
import com.example.androidgpssportsmap.model.SessionType
import com.google.gson.JsonObject
import org.json.JSONArray
import org.json.JSONObject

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
                    localizationKey = item.getString("localizationKey"),
                    fastPaceSecondsPerKilometer = item.getInt("fastPaceSecondsPerKilometer"),
                    slowPaceSecondsPerKilometer = item.getInt("slowPaceSecondsPerKilometer")
                )
            )
        }
        val cancelButton = findViewById<Button>(R.id.cancel_button)
        cancelButton.setOnClickListener {
            onBackPressed()
        }

        val sessionSpinner = findViewById<Spinner>(R.id.activity_spinner)
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, sessionTypes)
        sessionSpinner.adapter = adapter

    }
}