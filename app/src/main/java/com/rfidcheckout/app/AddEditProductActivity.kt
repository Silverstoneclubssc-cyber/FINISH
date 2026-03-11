package com.rfidcheckout.app

import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.rfidcheckout.app.data.EpcRepository
import com.rfidcheckout.app.rfid.RFIDManager
import kotlinx.coroutines.launch

class AddEditProductActivity : ComponentActivity() {

    private lateinit var rfidManager: RFIDManager
    private lateinit var epcField: EditText
    private lateinit var nameField: EditText
    private lateinit var variationIdField: EditText
    private lateinit var scanButton: Button
    private lateinit var saveButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_product)

        // Ensure Repository is initialized
        EpcRepository.init(this)

        rfidManager = RFIDManager()
        rfidManager.initReader()

        epcField = findViewById(R.id.editEpc)
        nameField = findViewById(R.id.editName)
        variationIdField = findViewById(R.id.editVariationId)
        scanButton = findViewById(R.id.btnScanEpc)
        saveButton = findViewById(R.id.btnSave)

        scanButton.setOnClickListener {
            Toast.makeText(this, "Scanning... Bring tag close.", Toast.LENGTH_SHORT).show()
            rfidManager.startScan { epc ->
                runOnUiThread {
                    epcField.setText(epc)
                    rfidManager.stopScan()
                    Toast.makeText(this, "Tag Scanned!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        saveButton.setOnClickListener {
            val epc = epcField.text.toString().trim()
            val name = nameField.text.toString().trim()
            val variationId = variationIdField.text.toString().trim()

            if (epc.isEmpty() || name.isEmpty() || variationId.isEmpty()) {
                Toast.makeText(this, "Please fill all fields!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Call the suspend function inside a coroutine
            lifecycleScope.launch {
                try {
                    EpcRepository.addMapping(epc, name, variationId)
                    runOnUiThread {
                        Toast.makeText(this@AddEditProductActivity, "Mapping Saved to Database!", Toast.LENGTH_LONG).show()
                        finish()
                    }
                } catch (e: Exception) {
                    Log.e("RFID_SAVE", "Failed to save mapping", e)
                    runOnUiThread {
                        Toast.makeText(this@AddEditProductActivity, "Save Failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        rfidManager.stopScan()
    }
}
