package com.example.androidgpssportsmap

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.androidgpssportsmap.utils.isAuthenticated
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.text.Spannable
import android.text.SpannableString
import android.text.style.RelativeSizeSpan
import android.util.Log
import android.util.MutableInt
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.PopupWindow
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import androidx.transition.Visibility
import com.example.androidgpssportsmap.utils.forgetSession
import com.example.androidgpssportsmap.utils.getCurrent
import com.example.androidgpssportsmap.utils.getPointsUpTo
import com.example.androidgpssportsmap.utils.getSessionTypes
import com.example.androidgpssportsmap.utils.hasCurrent
import com.example.androidgpssportsmap.utils.initAuthPrefs
import com.example.androidgpssportsmap.utils.initSessionPrefs
import com.example.androidgpssportsmap.utils.logout
import com.example.androidgpssportsmap.utils.recordPosition
import com.example.androidgpssportsmap.utils.renew
import com.example.androidgpssportsmap.utils.stopSession

import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import com.google.gson.JsonObject
import kotlinx.coroutines.launch
import okio.IOException
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Text
import retrofit2.HttpException


class MainActivity : AppCompatActivity(), OnMapReadyCallback {

    private var startX = 0f
    private var startY = 0f

    private var isFollowing = false
    private lateinit var locationRequest: LocationRequest
    private lateinit var locationCallback: LocationCallback
    private lateinit var mMap: GoogleMap
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val locationPermissionRequest =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val fineLocation = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
            val coarseLocation = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

            if (fineLocation || coarseLocation) {
                enableLocation()
            }
        }
    lateinit var sessionTypes: JSONArray

    private var authChecked = false
    private var routePolyline: Polyline? = null
    private val routeCoordinates = mutableListOf<LatLng>()
    private val checkpointMarkers = mutableListOf<Marker>()
    private val waypointMarkers = mutableListOf<Marker>()

    private var latestWaypoint: Marker? = null

    private var showAllWps = false

    private val recordingFrequencyMs = 10_000L

    private var lastRecordingTime = 0L
    private var isMovementActive = false
    private var isRecordingLocationUpdates = false

    private lateinit var recordingLocationRequest: LocationRequest
    private lateinit var recordingLocationCallback: LocationCallback

    private var last_drawn_id: Long = -1

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            if (authChecked) movementView() else {
                if (!isAuthenticated() || !renew()) {
                    logout()
                    startActivity(Intent(this@MainActivity, LoginActivity::class.java))
                    finish()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (isFollowing) startFollowing()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        //// Async auth check, api calls
        initAuthPrefs(this)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        //// Location and Map initalization thing
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        recordingLocationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            recordingFrequencyMs
        )
            .setMinUpdateIntervalMillis(recordingFrequencyMs)
            .build()
        recordingLocationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                if (!isMovementActive) return
                val location = locationResult.lastLocation ?: return
                val currentTime = android.os.SystemClock.elapsedRealtime()
                if (currentTime - lastRecordingTime >= recordingFrequencyMs) {
                    lastRecordingTime = currentTime
                    lifecycleScope.launch {
                        try {
                            recordPosition(
                                "LOC",
                                location.latitude,
                                location.longitude,
                                this@MainActivity
                            )
                        } catch (e: Exception) {
                            Log.e("GPS", "Position recording failed", e)
                        }
                    }
                }
            }
        }
        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as? SupportMapFragment
        mapFragment?.getMapAsync(this)
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                for (location in locationResult.locations) {
                    if (isFollowing) {
                        val position = LatLng(
                            location.latitude,
                            location.longitude
                        )

                        mMap.animateCamera(
                            CameraUpdateFactory.newLatLng(position)
                        )
                    }
                }
            }
        }
        ////


        //// Drawer Open
        val botBar = findViewById<LinearLayout>(R.id.bottom_stats)
        val drawer = findViewById<androidx.drawerlayout.widget.DrawerLayout>(R.id.main_drawer)
        botBar.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    true
                }

                MotionEvent.ACTION_UP -> {
                    val endX = event.x
                    val endY = event.y
                    val deltaX = endX - startX
                    val deltaY = endY - startY

                    if (Math.abs(deltaX) > Math.abs(deltaY)) {
                        if (deltaX > 0.5) {
                            drawer.open()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        val referenceDrawer = findViewById<LinearLayout>(R.id.reference_drawer)
        val drawerHandle = findViewById<TextView>(R.id.drawer_handle)
        drawerHandle.setOnClickListener {
            if (referenceDrawer.visibility == View.VISIBLE) {

                referenceDrawer.visibility = View.GONE
                drawerHandle.text = "⌃"
            } else {
                referenceDrawer.visibility = View.VISIBLE
                drawerHandle.text = "⌄"
            }
        }
        ////


        //// Movement Management
        initSessionPrefs(this)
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
            intent.putExtra ("isNew", "true")
            startActivity(intent)
        }

        lifecycleScope.launch {
            try {
                if (!isAuthenticated() || !renew()) {
                    logout()
                    startActivity(Intent(this@MainActivity, LoginActivity::class.java))
                    finish()
                    return@launch
                }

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
                isMovementActive = false
                stopPositionRecording()
            } else {
                newMovButton.visibility = View.GONE
                currentMovementText.text = "Current: ${currentSession.get("name")}"
                stopButton.text = "Stop"
                isMovementActive = true
                startPositionRecording()
            }
        }
    }
    private fun enableLocation() {
        if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        mMap.isMyLocationEnabled = true

        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                val position = LatLng(
                    location.latitude,
                    location.longitude
                )

                mMap.moveCamera(
                    CameraUpdateFactory.newLatLngZoom(position, 17f)
                )
            }
        }
    }
    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        mMap.uiSettings.isCompassEnabled = false
        mMap.uiSettings.isMyLocationButtonEnabled = false

        val compassButton = findViewById<Button>(R.id.compass_button)

        mMap.setOnCameraMoveListener {
            compassButton.rotation = -mMap.cameraPosition.bearing
        }

        compassButton.setOnClickListener {
            mMap.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder(mMap.cameraPosition)
                        .bearing(0f)
                        .tilt(0f)
                        .build()
                )
            )
        }

        val followButton = findViewById<Button>(R.id.follow_button)

        followButton.text = SpannableString("◎").apply {
            setSpan(
                RelativeSizeSpan(1f),
                0,
                1,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }

        followButton.setOnClickListener {
            isFollowing = !isFollowing
            updateFollowButton()

            if (isFollowing) {
                startFollowing()
            } else {
                stopFollowing()
            }
        }

        if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            enableLocation()
        } else {
            locationPermissionRequest.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }

        mMap.setOnCameraMoveStartedListener { reason ->
            if (reason == GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE) {
                isFollowing = false
                stopFollowing()
                updateFollowButton()
            }
        }
    }
    private fun updateFollowButton() {
        val followButton = findViewById<Button>(R.id.follow_button)

        followButton.text = if (isFollowing) {
            "◉"
        } else {
            "◎"
        }
    }
    private fun startFollowing() {
        if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            1000L
        ).build()

        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            locationCallback,
            mainLooper
        )
    }
    private fun stopFollowing() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }
    private fun resetRoute() {
        routePolyline?.remove()
        routePolyline = null

        checkpointMarkers.forEach { it.remove() }
        checkpointMarkers.clear()

        waypointMarkers.forEach { it.remove() }
        waypointMarkers.clear()

        latestWaypoint = null

        routeCoordinates.clear()
        last_drawn_id = 0L
    }

    private fun updateRoute(showAllWps: Boolean = false) {

        val drawPoints = getPointsUpTo(last_drawn_id)

        if (drawPoints.isEmpty()) return

        if (routePolyline == null) {
            routePolyline = mMap.addPolyline(
                PolylineOptions()
                    .color(Color.BLUE)
                    .width(8f)
                    .geodesic(false)
            )
        }

        for (point in drawPoints) {

            val position = LatLng(
                point.latitude,
                point.longitude
            )

            when (point.type) {

                "LOC" -> {
                    routeCoordinates.add(position)
                    routePolyline?.points = routeCoordinates
                }

                "CP" -> {
                    val marker = mMap.addMarker(
                        MarkerOptions()
                            .position(position)
                            .title("Checkpoint")
                            .icon(
                                BitmapDescriptorFactory.defaultMarker(
                                    BitmapDescriptorFactory.HUE_RED
                                )
                            )
                    )

                    marker?.let { checkpointMarkers.add(it) }
                }

                "WP" -> {

                    if (showAllWps) {

                        val marker = mMap.addMarker(
                            MarkerOptions()
                                .position(position)
                                .title("Waypoint")
                                .icon(
                                    BitmapDescriptorFactory.defaultMarker(
                                        BitmapDescriptorFactory.HUE_GREEN
                                    )
                                )
                        )

                        marker?.let { waypointMarkers.add(it) }

                    } else {

                        latestWaypoint?.remove()

                        latestWaypoint = mMap.addMarker(
                            MarkerOptions()
                                .position(position)
                                .title("Latest waypoint")
                                .icon(
                                    BitmapDescriptorFactory.defaultMarker(
                                        BitmapDescriptorFactory.HUE_GREEN
                                    )
                                )
                        )
                    }
                }
            }

            last_drawn_id = point.id
        }
    }
    private fun startPositionRecording() {

        if (isRecordingLocationUpdates) return

        if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        lastRecordingTime = 0L
        isRecordingLocationUpdates = true

        fusedLocationClient.requestLocationUpdates(
            recordingLocationRequest,
            recordingLocationCallback,
            mainLooper
        )
    }

    private fun stopPositionRecording() {

        if (!isRecordingLocationUpdates) return

        fusedLocationClient.removeLocationUpdates(
            recordingLocationCallback
        )

        isRecordingLocationUpdates = false
    }
}