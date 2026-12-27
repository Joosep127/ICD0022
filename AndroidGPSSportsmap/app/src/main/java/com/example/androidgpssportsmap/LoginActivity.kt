package com.example.androidgpssportsmap

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.text.TextWatcher
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.androidgpssportsmap.utils.isAuthenticated
import com.example.androidgpssportsmap.utils.register
import com.example.androidgpssportsmap.utils.login
import kotlinx.coroutines.launch
import retrofit2.HttpException

class LoginActivity : AppCompatActivity() {


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)


        enableEdgeToEdge()
        setContentView(R.layout.activity_auth)

        redirect()

        val email_input = findViewById<EditText>(R.id.email_input)
        val password_input = findViewById<EditText>(R.id.password_input)
        val conf_password_input = findViewById<EditText>(R.id.confirm_password_input)


        val auth_button = findViewById<Button>(R.id.auth_button)
        val auth_error = findViewById<TextView>(R.id.auth_error)

        val switch_mode_text = findViewById<TextView>(R.id.switch_auth_mode)

        val inputs = listOf(email_input, password_input, conf_password_input)

        inputs.forEach { input ->
            input.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    error_check()
                }

                override fun afterTextChanged(s: Editable?) = Unit
            })
        }


        var register_mode = false
        switch_mode_text.setOnClickListener {
            register_mode = !register_mode

            if (register_mode) {
                switch_mode_text.text = "Already have an account?"
                conf_password_input.visibility = View.VISIBLE
            } else {
                switch_mode_text.text = "Create an account"
                conf_password_input.text.clear()
                conf_password_input.visibility = View.GONE
            }

            error_check()
        }

        auth_button.setOnClickListener {
            if (!error_check()) {
                return@setOnClickListener
            }

            if (register_mode) {
                lifecycleScope.launch {
                    try {
                        register(
                            email_input.text.toString().trim(),
                            password_input.text.toString()
                        )

                        redirect()
                    } catch (e: HttpException) {
                        val errorBody = e.response()?.errorBody()?.string()

                        Log.e("LOGIN", "HTTP ${e.code()}")
                        Log.e("LOGIN", errorBody ?: "No error body")
                        auth_error.text = "Register failed: HTTP ${e.code()}"
                        auth_error.visibility = View.VISIBLE
                    } catch (e: Exception) {
                        auth_error.text = "Something went wrong: ${e.message}"
                        auth_error.visibility = View.VISIBLE
                    }
                }
            } else {
                lifecycleScope.launch {
                    try {
                        login(
                            email_input.text.toString().trim(),
                            password_input.text.toString()
                        )

                        redirect()
                    } catch (e: HttpException) {
                        auth_error.text = "Login failed: HTTP ${e.code()}"
                        auth_error.visibility = View.VISIBLE
                    } catch (e: Exception) {
                        auth_error.text = "Something went wrong: ${e.message}"
                        auth_error.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    private fun redirect() {
        if (isAuthenticated()) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
    }
    private fun error_check(): Boolean {
        val email_input = findViewById<EditText>(R.id.email_input)
        val password_input = findViewById<EditText>(R.id.password_input)
        val conf_password_input = findViewById<EditText>(R.id.confirm_password_input)
        val auth_error = findViewById<TextView>(R.id.auth_error)

        val email = email_input.text.toString().trim()
        val password = password_input.text.toString()
        val confirmPassword = conf_password_input.text.toString()

        val error = when {
            email.isBlank() ->
                "Email is required"

            !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                "Enter a valid email address"

            password.isBlank() ->
                "Password is required"

            password.length < 6 ->
                "Password must be at least 6 characters"

            !password.any { it.isUpperCase() } ->
                "Password must contain at least one uppercase letter"

            !password.any { it.isDigit() } ->
                "Password must contain at least one digit"

            !password.any { !it.isLetterOrDigit() } ->
                "Password must contain at least one special character"

            conf_password_input.visibility == View.VISIBLE &&
                    confirmPassword.isBlank() ->
                "Please confirm your password"

            conf_password_input.visibility == View.VISIBLE &&
                    confirmPassword != password ->
                "Passwords do not match"

            else -> null
        }

        auth_error.text = error.orEmpty()
        auth_error.visibility =
            if (error == null) View.GONE else View.VISIBLE

        return error == null
    }
}