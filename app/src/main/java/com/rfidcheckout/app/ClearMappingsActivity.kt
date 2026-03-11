package com.rfidcheckout.app

import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.rfidcheckout.app.data.EpcProductMapping
import com.rfidcheckout.app.data.EpcRepository
import com.rfidcheckout.app.rfid.RFIDManager
import kotlinx.coroutines.launch

class ClearMappingsActivity : ComponentActivity() {

    private lateinit var rfidManager: RFIDManager
    private lateinit var container: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var powerLabel: TextView
    private lateinit var btnScan: Button
    private var isScanning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        EpcRepository.init(this)
        rfidManager = RFIDManager()
        rfidManager.initReader()

        val scrollView = ScrollView(this).apply {
            layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            isFillViewport = true
        }

        val rootLayout = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        // 1. Power Control Section
        powerLabel = TextView(this).apply {
            text = "Read Power: 1 dBm"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 10)
        }
        rootLayout.addView(powerLabel)

        val powerSlider = SeekBar(this).apply {
            max = 29
            progress = 0
            setPadding(40, 20, 40, 40)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val dbm = 1 + progress
                    powerLabel.text = "Read Power: $dbm dBm"
                    rfidManager.setPower(dbm)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        rootLayout.addView(powerSlider)

        // 2. Scan Button
        btnScan = Button(this).apply {
            text = "START SCAN"
            setOnClickListener { toggleScan() }
        }
        rootLayout.addView(btnScan)

        statusText = TextView(this).apply {
            text = "Loading mappings..."
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, 48, 0, 48)
        }
        rootLayout.addView(statusText)

        container = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            orientation = LinearLayout.VERTICAL
        }
        rootLayout.addView(container)

        val btnBack = Button(this).apply {
            text = "BACK"
            setOnClickListener { 
                stopScan()
                finish() 
            }
        }
        rootLayout.addView(btnBack)

        scrollView.addView(rootLayout)
        setContentView(scrollView)

        loadMappings()
    }

    private fun toggleScan() {
        if (isScanning) {
            stopScan()
        } else {
            startScan()
        }
    }

    private fun startScan() {
        isScanning = true
        btnScan.text = "STOP SCAN"
        rfidManager.startScan { epc ->
            // Optionally highlight the scanned tag in the list if it matches
            Log.d("MANAGE_SCAN", "Detected: $epc")
        }
    }

    private fun stopScan() {
        isScanning = false
        btnScan.text = "START SCAN"
        rfidManager.stopScan()
    }

    private fun loadMappings() {
        lifecycleScope.launch {
            val mappings = EpcRepository.getAllMappings()
            runOnUiThread {
                container.removeAllViews()
                if (mappings.isEmpty()) {
                    statusText.text = "No mappings found."
                } else {
                    statusText.text = "All Registered Tags (${mappings.size}):"
                    val grouped = mappings.groupBy { it.name }
                    
                    grouped.forEach { (name, tags) ->
                        val groupLabel = TextView(this@ClearMappingsActivity).apply {
                            text = "\n📦 $name (${tags.size} tags)"
                            textSize = 16f
                            setPadding(0, 20, 0, 10)
                        }
                        container.addView(groupLabel)

                        tags.forEach { mapping ->
                            addMappingRow(mapping)
                        }
                    }
                }
            }
        }
    }

    private fun addMappingRow(mapping: EpcProductMapping) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            setPadding(0, 10, 0, 10)
            gravity = Gravity.CENTER_VERTICAL
        }

        val infoText = TextView(this).apply {
            text = "EPC: ${mapping.epc}"
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        }

        val btnDelete = Button(this).apply {
            text = "DELETE"
            textSize = 12f
            setOnClickListener {
                deleteMapping(mapping)
            }
        }

        row.addView(infoText)
        row.addView(btnDelete)
        container.addView(row)
    }

    private fun deleteMapping(mapping: EpcProductMapping) {
        lifecycleScope.launch {
            try {
                EpcRepository.deleteMapping(mapping.epc)
                runOnUiThread {
                    Toast.makeText(this@ClearMappingsActivity, "Deleted ${mapping.epc}", Toast.LENGTH_SHORT).show()
                    loadMappings() 
                }
            } catch (e: Exception) {
                Log.e("CLEAR", "Delete failed", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopScan()
    }
}
