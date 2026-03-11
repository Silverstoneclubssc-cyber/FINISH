package com.rfidcheckout.app

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity

class AdminActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scrollView = ScrollView(this).apply {
            layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            isFillViewport = true
        }

        val layout = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 48, 48, 48)
        }

        val title = TextView(this).apply {
            text = "ADMIN MANAGEMENT"
            textSize = 24f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }
        layout.addView(title)

        // 1. Inventory Mode Button
        val inventoryButton = Button(this).apply {
            text = "INVENTORY MODE"
            setOnClickListener {
                startActivity(Intent(this@AdminActivity, InventoryActivity::class.java))
            }
        }
        layout.addView(inventoryButton)

        // 2. Track Item Button
        val trackButton = Button(this).apply {
            text = "TRACK ITEM"
            setOnClickListener {
                startActivity(Intent(this@AdminActivity, TrackItemActivity::class.java))
            }
        }
        layout.addView(trackButton)

        // 3. Manage Items Button
        val manageButton = Button(this).apply {
            text = "MANAGE ITEMS"
            setOnClickListener {
                startActivity(Intent(this@AdminActivity, AddEditProductActivity::class.java))
            }
        }
        layout.addView(manageButton)

        // 4. Batch Mapping Button
        val batchButton = Button(this).apply {
            text = "BATCH MAPPING"
            setOnClickListener {
                val intent = Intent(this@AdminActivity, BatchMappingActivity::class.java).apply {
                    putExtra("VARIATION_ID", "EFW4VSFC72IRRT27U6DC6CG5") // Earring A ID
                    putExtra("PRODUCT_NAME", "Earring A")
                }
                startActivity(intent)
            }
        }
        layout.addView(batchButton)

        // 5. Manage Registered Tags Button
        val manageTagsButton = Button(this).apply {
            text = "MANAGE REGISTERED TAGS"
            setOnClickListener {
                startActivity(Intent(this@AdminActivity, ClearMappingsActivity::class.java))
            }
        }
        layout.addView(manageTagsButton)

        // Back Button
        val backButton = Button(this).apply {
            text = "EXIT ADMIN"
            setOnClickListener { finish() }
            setPadding(0, 48, 0, 0)
        }
        layout.addView(backButton)

        scrollView.addView(layout)
        setContentView(scrollView)
    }
}
