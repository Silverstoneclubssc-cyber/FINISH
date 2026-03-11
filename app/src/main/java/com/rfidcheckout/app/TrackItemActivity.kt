package com.rfidcheckout.app

import android.os.Bundle
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.rfidcheckout.app.data.EpcRepository
import com.rfidcheckout.app.rfid.RFIDManager
import kotlinx.coroutines.launch

class TrackItemActivity : ComponentActivity() {

    private lateinit var rfidManager: RFIDManager
    private lateinit var txtProduct: TextView
    private lateinit var txtPowerLabel: TextView
    private lateinit var powerSlider: SeekBar
    private lateinit var btnToggle: Button
    private lateinit var txtStatus: TextView
    private lateinit var txtCount: TextView
    private lateinit var txtDetails: TextView
    private lateinit var btnBack: Button

    private var targetProductName: String = "Earring A" // Default for now
    private val targetEpcs = mutableSetOf<String>()
    private val foundEpcs = mutableSetOf<String>()
    private var isTracking = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_track_item)

        EpcRepository.init(this)

        txtProduct = findViewById(R.id.txtTrackProduct)
        txtPowerLabel = findViewById(R.id.txtTrackPowerLabel)
        powerSlider = findViewById(R.id.trackPowerSlider)
        btnToggle = findViewById(R.id.btnToggleTrack)
        txtStatus = findViewById(R.id.txtTrackStatus)
        txtCount = findViewById(R.id.txtTrackCount)
        txtDetails = findViewById(R.id.txtTrackDetails)
        btnBack = findViewById(R.id.btnBackTrack)

        // Load all EPCs for the target product
        lifecycleScope.launch {
            val allMappings = EpcRepository.getAllMappings()
            val productMappings = allMappings.filter { it.name == targetProductName }
            targetEpcs.addAll(productMappings.map { it.epc })
            
            runOnUiThread {
                txtProduct.text = "Target: $targetProductName (${targetEpcs.size} tags registered)"
                updateCountUI()
            }
        }

        rfidManager = RFIDManager()
        rfidManager.initReader()
        
        // Power Slider (1 to 30 dBm)
        powerSlider.progress = 24 // 25 dBm
        txtPowerLabel.text = "Read Power: 25 dBm"
        rfidManager.setPower(25)

        powerSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val dbm = 1 + progress
                txtPowerLabel.text = "Read Power: $dbm dBm"
                rfidManager.setPower(dbm)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        btnToggle.setOnClickListener {
            if (isTracking) stopTracking() else startTracking()
        }

        btnBack.setOnClickListener {
            stopTracking()
            finish()
        }
    }

    private fun startTracking() {
        if (targetEpcs.isEmpty()) {
            txtStatus.text = "Status: No tags registered for $targetProductName"
            return
        }

        isTracking = true
        btnToggle.text = "STOP TRACKING"
        txtStatus.text = "Status: Searching..."
        txtStatus.setBackgroundColor(0xFFF0F0F0.toInt())

        rfidManager.startScan { epc ->
            if (targetEpcs.contains(epc)) {
                if (!foundEpcs.contains(epc)) {
                    foundEpcs.add(epc)
                    runOnUiThread {
                        txtStatus.text = "Status: MATCH FOUND!"
                        txtStatus.setBackgroundColor(0xFF4CAF50.toInt()) // Green
                        txtDetails.append("• Found: $epc\n")
                        updateCountUI()
                    }
                }
            }
        }
    }

    private fun stopTracking() {
        isTracking = false
        rfidManager.stopScan()
        btnToggle.text = "START TRACKING"
        txtStatus.text = "Status: Paused"
        txtStatus.setBackgroundColor(0xFFF0F0F0.toInt())
    }

    private fun updateCountUI() {
        txtCount.text = "Items Found: ${foundEpcs.size} / ${targetEpcs.size}"
    }

    override fun onDestroy() {
        super.onDestroy()
        rfidManager.stopScan()
    }
}
