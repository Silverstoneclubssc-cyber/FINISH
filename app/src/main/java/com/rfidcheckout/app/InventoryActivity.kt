package com.rfidcheckout.app

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.rfidcheckout.app.data.EpcRepository
import com.rfidcheckout.app.rfid.RFIDManager
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

class InventoryActivity : ComponentActivity() {

    private lateinit var rfidManager: RFIDManager
    private lateinit var txtStatus: TextView
    private lateinit var txtResults: TextView
    private lateinit var txtPowerLabel: TextView
    private lateinit var powerSlider: SeekBar
    private lateinit var btnToggle: Button
    private lateinit var btnClear: Button
    private lateinit var btnExport: Button
    private lateinit var btnBack: Button

    private val scannedEpcs = mutableSetOf<String>()
    private var isScanning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_inventory)

        EpcRepository.init(this)

        txtStatus = findViewById(R.id.txtInventoryStatus)
        txtResults = findViewById(R.id.txtInventoryResults)
        txtPowerLabel = findViewById(R.id.txtInventoryPowerLabel)
        powerSlider = findViewById(R.id.inventoryPowerSlider)
        btnToggle = findViewById(R.id.btnToggleInventory)
        btnClear = findViewById(R.id.btnClearInventory)
        btnExport = findViewById(R.id.btnExportCsv)
        btnBack = findViewById(R.id.btnBackToMain)

        rfidManager = RFIDManager()
        rfidManager.initReader()
        
        // Setup Power Slider (1 to 30 dBm)
        powerSlider.progress = 24 // Default to 25 dBm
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
            if (isScanning) stopInventory() else startInventory()
        }

        btnClear.setOnClickListener {
            synchronized(scannedEpcs) {
                scannedEpcs.clear()
            }
            updateResultsUI()
        }

        btnExport.setOnClickListener {
            exportToCsv()
        }

        btnBack.setOnClickListener {
            stopInventory()
            finish()
        }
    }

    private fun startInventory() {
        isScanning = true
        btnToggle.text = "STOP SCAN"
        txtStatus.text = "Scanning... Total Unique Tags: ${scannedEpcs.size}"

        rfidManager.startScan { epc ->
            synchronized(scannedEpcs) {
                if (!scannedEpcs.contains(epc)) {
                    scannedEpcs.add(epc)
                    updateResultsUI()
                }
            }
        }
    }

    private fun stopInventory() {
        isScanning = false
        rfidManager.stopScan()
        btnToggle.text = "START SCAN"
        txtStatus.text = "Scan Paused. Total Unique Tags: ${scannedEpcs.size}"
    }

    private fun updateResultsUI() {
        lifecycleScope.launch {
            val epcSnapshot = synchronized(scannedEpcs) { scannedEpcs.toList() }
            
            val productCounts = epcSnapshot
                .map { EpcRepository.getProduct(it)?.name ?: "Unmapped ($it)" }
                .groupingBy { it }
                .eachCount()

            val resultText = StringBuilder()
            productCounts.toSortedMap().forEach { (name, count) ->
                resultText.append("• $name: $count\n")
            }

            runOnUiThread {
                txtResults.text = if (resultText.isEmpty()) "No items scanned yet." else resultText.toString()
                txtStatus.text = "Total Unique Tags: ${epcSnapshot.size}"
                btnExport.isEnabled = epcSnapshot.isNotEmpty()
            }
        }
    }

    private fun exportToCsv() {
        lifecycleScope.launch {
            val epcSnapshot = synchronized(scannedEpcs) { scannedEpcs.toList() }
            if (epcSnapshot.isEmpty()) {
                runOnUiThread { Toast.makeText(this@InventoryActivity, "No data to export", Toast.LENGTH_SHORT).show() }
                return@launch
            }

            val productCounts = epcSnapshot
                .map { EpcRepository.getProduct(it)?.name ?: "Unmapped ($it)" }
                .groupingBy { it }
                .eachCount()

            val csvContent = StringBuilder("Product,Quantity\n")
            productCounts.toSortedMap().forEach { (name, count) ->
                csvContent.append("\"$name\",$count\n")
            }

            try {
                // Use external cache dir if available for better sharing compatibility
                val baseDir = getExternalCacheDir() ?: cacheDir
                val file = File(baseDir, "inventory_report.csv")
                
                FileOutputStream(file).use { it.write(csvContent.toString().toByteArray()) }

                val uri = FileProvider.getUriForFile(this@InventoryActivity, "${packageName}.fileprovider", file)
                
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_SUBJECT, "RFID Inventory Export")
                    putExtra(Intent.EXTRA_STREAM, uri)
                    // Granting permissions explicitly via ClipData
                    clipData = ClipData.newRawUri("Inventory CSV", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

                runOnUiThread {
                    Toast.makeText(this@InventoryActivity, "Generating CSV...", Toast.LENGTH_SHORT).show()
                    startActivity(Intent.createChooser(shareIntent, "Save or Send Inventory"))
                }
                
            } catch (e: Exception) {
                Log.e("INVENTORY", "Export failed", e)
                runOnUiThread { Toast.makeText(this@InventoryActivity, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        rfidManager.stopScan()
    }
}
