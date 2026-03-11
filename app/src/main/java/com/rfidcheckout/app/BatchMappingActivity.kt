package com.rfidcheckout.app

import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.rfidcheckout.app.data.EpcRepository
import com.rfidcheckout.app.rfid.RFIDManager
import kotlinx.coroutines.launch

class BatchMappingActivity : ComponentActivity() {

    private lateinit var rfidManager: RFIDManager
    private lateinit var txtSelectedProduct: TextView
    private lateinit var txtBatchPowerLabel: TextView
    private lateinit var batchPowerSlider: SeekBar
    private lateinit var btnToggleBatchScan: Button
    private lateinit var txtAnalysedEpc: TextView
    private lateinit var btnConfirmMapping: Button
    private lateinit var txtBatchStatus: TextView
    private lateinit var txtMappedList: TextView
    private lateinit var btnFinish: Button

    private var targetVariationId: String = ""
    private var targetProductName: String = ""
    private var lastAnalysedEpc: String? = null
    private var isAnalysing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_batch_mapping)

        EpcRepository.init(this)

        targetVariationId = intent.getStringExtra("VARIATION_ID") ?: ""
        targetProductName = intent.getStringExtra("PRODUCT_NAME") ?: "Unknown Product"

        txtSelectedProduct = findViewById(R.id.txtSelectedProduct)
        txtBatchPowerLabel = findViewById(R.id.txtBatchPowerLabel)
        batchPowerSlider = findViewById(R.id.batchPowerSlider)
        btnToggleBatchScan = findViewById(R.id.btnToggleBatchScan)
        txtAnalysedEpc = findViewById(R.id.txtAnalysedEpc)
        btnConfirmMapping = findViewById(R.id.btnConfirmMapping)
        txtBatchStatus = findViewById(R.id.txtBatchStatus)
        txtMappedList = findViewById(R.id.txtMappedList)
        btnFinish = findViewById(R.id.btnFinishBatch)

        txtSelectedProduct.text = "Target Product: $targetProductName"

        rfidManager = RFIDManager()
        rfidManager.initReader()

        // Power Slider Logic
        batchPowerSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val dbm = 1 + progress
                txtBatchPowerLabel.text = "Read Power: $dbm dBm"
                rfidManager.setPower(dbm)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Start/Stop Analysing
        btnToggleBatchScan.setOnClickListener {
            if (isAnalysing) {
                stopAnalysing()
            } else {
                startAnalysing()
            }
        }

        // Confirm Mapping
        btnConfirmMapping.setOnClickListener {
            val epc = lastAnalysedEpc
            if (epc != null) {
                lifecycleScope.launch {
                    EpcRepository.addMapping(epc, targetVariationId, targetProductName)
                    runOnUiThread {
                        txtBatchStatus.text = "Status: Successfully Mapped $epc"
                        txtMappedList.append("• $epc -> $targetProductName\n")
                        btnConfirmMapping.isEnabled = false
                        txtAnalysedEpc.text = "Analysed EPC: Mapped!"
                    }
                }
            }
        }

        btnFinish.setOnClickListener {
            stopAnalysing()
            finish()
        }
    }

    private fun startAnalysing() {
        isAnalysing = true
        btnToggleBatchScan.text = "STOP ANALYSING"
        txtBatchStatus.text = "Status: Analysing... Bring tag close."
        
        rfidManager.startScan { epc ->
            runOnUiThread {
                lastAnalysedEpc = epc
                txtAnalysedEpc.text = "Analysed EPC: $epc"
                btnConfirmMapping.isEnabled = true
                txtBatchStatus.text = "Status: Tag Detected. Click Confirm to Map."
            }
        }
    }

    private fun stopAnalysing() {
        isAnalysing = false
        rfidManager.stopScan()
        btnToggleBatchScan.text = "START ANALYSING"
        txtBatchStatus.text = "Status: Paused"
    }

    override fun onDestroy() {
        super.onDestroy()
        rfidManager.stopScan()
    }
}
