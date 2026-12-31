package com.example.androidgpssportsmap

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.lifecycleScope
import com.example.androidgpssportsmap.utils.LOCATION_PERMISSIONS
import com.example.androidgpssportsmap.utils.MapController
import com.example.androidgpssportsmap.utils.PositionRecorder
import com.example.androidgpssportsmap.utils.RouteRenderer
import com.example.androidgpssportsmap.utils.getCurrent
import com.example.androidgpssportsmap.utils.getSessionTypes
import com.example.androidgpssportsmap.utils.get_time
import com.example.androidgpssportsmap.utils.hasLocationPermission
import com.example.androidgpssportsmap.utils.initAuthPrefs
import com.example.androidgpssportsmap.utils.initSessionPrefs
import com.example.androidgpssportsmap.utils.initStatUtils
import com.example.androidgpssportsmap.utils.isAuthenticated
import com.example.androidgpssportsmap.utils.logout
import com.example.androidgpssportsmap.utils.onSwipeRight
import com.example.androidgpssportsmap.utils.renew
import com.example.androidgpssportsmap.utils.resetStats
import com.example.androidgpssportsmap.utils.setupCollapsiblePanel
import com.example.androidgpssportsmap.utils.stopSession
import com.example.androidgpssportsmap.utils.updateStats
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import kotlinx.coroutines.delay
import okio.IOException
import kotlinx.coroutines.launch
import org.json.JSONArray
import retrofit2.HttpException

class MainActivity : AppCompatActivity(), OnMapReadyCallback {

    private var mapController: MapController? = null
    private var routeRenderer: RouteRenderer? = null
    private lateinit var positionRecorder: PositionRecorder
    lateinit var sessionTypes: JSONArray
    private var authChecked = false

    private var sessionStartTime = 0L

    private var statsJob: kotlinx.coroutines.Job? = null

    private fun startStatsUpdater() {
        if (statsJob?.isActive == true) return

        statsJob = lifecycleScope.launch {
            while (true) {
                updateStats(
                    findViewById(android.R.id.content),
                    sessionStartTime
                )
                delay(1000)
            }
        }
    }

    private fun stopStatsUpdater() {
        statsJob?.cancel()
        statsJob = null
    }

    private val locationPermissionRequest =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            if (permissions.values.any { it }) mapController?.showMyLocation()
        }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initAuthPrefs(this)
        initSessionPrefs(this)
        initStatUtils(this)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        positionRecorder = PositionRecorder(
            this,
            LocationServices.getFusedLocationProviderClient(this)
        ) {
            routeRenderer?.update()
        }

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as? SupportMapFragment
        mapFragment?.getMapAsync(this)

        setupDrawers()
        setupMovementButtons()
        loadInitialData()
    }

    override fun onStart() {
        super.onStart()
        mapController?.resumeFollowing()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            if (authChecked) movementView() else ensureAuthenticated()
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        val followButton = findViewById<Button>(R.id.follow_button)

        val controller = MapController(
            this,
            googleMap,
            LocationServices.getFusedLocationProviderClient(this)
        ) { isFollowing ->
            followButton.text = if (isFollowing) "◉" else "◎"
        }
        mapController = controller
        routeRenderer = RouteRenderer(googleMap)
        routeRenderer?.update()

        controller.bindCompass(findViewById(R.id.compass_button))
        followButton.text = "◎"
        followButton.setOnClickListener { controller.toggleFollow() }

        if (hasLocationPermission()) {
            controller.showMyLocation()
        } else {
            locationPermissionRequest.launch(LOCATION_PERMISSIONS)
        }
    }

    private fun setupDrawers() {
        val drawer = findViewById<DrawerLayout>(R.id.main_drawer)
        findViewById<LinearLayout>(R.id.bottom_stats).onSwipeRight { drawer.open() }

        setupCollapsiblePanel(
            handle = findViewById(R.id.drawer_handle),
            panel = findViewById(R.id.reference_drawer)
        )
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun setupMovementButtons() {
        val drawer = findViewById<DrawerLayout>(R.id.main_drawer)
        val stopButton = findViewById<Button>(R.id.start_stop_button)

        stopButton.setOnClickListener {
            stopButton.isEnabled = false
            lifecycleScope.launch {
                try {
                    if (getCurrent() == null) {
                        drawer.open()
                    } else {
                        stopSession()
                        movementView()
                    }
                } catch (e: HttpException) {
                    Log.e("API", "Start/stop failed: ${e.code()}", e)
                } catch (e: IOException) {
                    Log.e("API", "Start/stop network error", e)
                } finally {
                    stopButton.isEnabled = true
                }
            }
        }

        findViewById<Button>(R.id.new_session_button).setOnClickListener {
            if (!::sessionTypes.isInitialized) return@setOnClickListener
            val intent = Intent(this, SessionPopup::class.java)
            intent.putExtra("sessionTypes", sessionTypes.toString())
            intent.putExtra("isNew", "true")
            startActivity(intent)
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun loadInitialData() {
        lifecycleScope.launch {
            try {
                if (!ensureAuthenticated()) return@launch

                authChecked = true
                movementView()
                getSessionTypes()?.let { sessionTypes = it }
            } catch (e: HttpException) {
                Log.e("AUTH", "Server error ${e.code()}", e)
            } catch (e: IOException) {
                Log.e("AUTH", "Network error", e)
            }
        }
    }

    /** Sends the user to the login screen if the session can't be renewed. */
    private suspend fun ensureAuthenticated(): Boolean {
        if (isAuthenticated() && renew()) return true

        logout()
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
        return false
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun movementView() {
        lifecycleScope.launch {
            val currentSession = try {
                getCurrent()
            } catch (e: HttpException) {
                Log.e("API", "getCurrent failed: ${e.code()}", e)
                return@launch
            } catch (e: IOException) {
                Log.e("API", "getCurrent network error", e)
                return@launch
            }

            val newMovButton = findViewById<Button>(R.id.new_session_button)
            val stopButton = findViewById<Button>(R.id.start_stop_button)
            val currentMovementText = findViewById<TextView>(R.id.activity_name)

            if (currentSession == null) {
                newMovButton.visibility = View.VISIBLE
                currentMovementText.text = "No active movement"
                stopButton.text = "☰"

                resetStats(findViewById(android.R.id.content))
                positionRecorder.stop()
                stopStatsUpdater()

                sessionStartTime = 0L

            } else {
                newMovButton.visibility = View.GONE
                currentMovementText.text = "Current: ${currentSession.get("name")}"
                stopButton.text = "Stop"

                positionRecorder.start()

                if (sessionStartTime == 0L) {
                    sessionStartTime = get_time() ?: System.currentTimeMillis()
                }

                startStatsUpdater()
            }
        }
    }
}
