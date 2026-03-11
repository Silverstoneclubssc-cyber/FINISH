package com.rfidcheckout.app

import android.app.AlertDialog
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.rfidcheckout.app.checkout.CheckoutCart
import com.rfidcheckout.app.data.CatalogRepository
import com.rfidcheckout.app.data.EpcRepository
import com.rfidcheckout.app.data.ScanFilter
import com.rfidcheckout.app.network.SquareOrderService
import com.rfidcheckout.app.rfid.RFIDManager
import com.squareup.square.SquareClient
import com.squareup.square.checkout.types.CreatePaymentLinkRequest
import com.squareup.square.core.Environment
import com.squareup.square.core.SquareApiException
import com.squareup.square.types.Currency
import com.squareup.square.types.CreateOrderRequest
import com.squareup.square.types.Order
import com.squareup.square.types.OrderLineItem
import com.squareup.square.types.Money
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity() {

    private lateinit var rfidManager: RFIDManager
    private lateinit var textView: TextView
    private lateinit var powerLabel: TextView
    private lateinit var juiceButton: Button
    private lateinit var cashButton: Button
    private lateinit var clearButton: Button
    private lateinit var manageButton: Button
    private lateinit var batchButton: Button
    private lateinit var inventoryButton: Button
    private lateinit var trackButton: Button
    private lateinit var scanButton: Button
    private lateinit var squareClient: SquareClient
    private val activeTags = mutableSetOf<String>()
    private var isScanning = false

    // PRINTER CONFIGURATION
    private val USE_NETWORK_PRINTER = true
    private val PRINTER_IP = "192.168.8.100" // Change to your printer's IP
    private val PRINTER_PORT = 9100

    private val paymentLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            handlePaymentSuccess("Card/Online")
        } else {
            runOnUiThread {
                updateCartUI()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize Repository with Room
        EpcRepository.init(this)

        // Debug: Log all mappings
        lifecycleScope.launch {
            val allMappings = EpcRepository.getAllMappings()
            Log.d("EPCMAP", "Stored Mappings: $allMappings")
        }

        // Root Layout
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

        // 1. Cart Status Text
        textView = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            textSize = 20f
            text = "Initializing RFID..."
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 40)
        }
        layout.addView(textView)

        // 2. Power Control Section
        powerLabel = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            textSize = 16f
            text = "Read Power: 1 dBm"
            gravity = Gravity.CENTER
            setPadding(0, 40, 0, 10)
        }
        layout.addView(powerLabel)

        val powerSlider = SeekBar(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            max = 29 // Range: 1 to 30 (0 to 29)
            progress = 0 // Default to 1 dBm
            setPadding(40, 20, 40, 40)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val dbm = 1 + progress // Robust formula: 1 to 30
                    powerLabel.text = "Read Power: $dbm dBm"
                    rfidManager.setPower(dbm)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        layout.addView(powerSlider)

        // 3. Mode Buttons
        val modeLayout = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val btnSales = Button(this).apply {
            text = "SALES MODE"
            setOnClickListener {
                powerSlider.progress = 4 // 1 + 4 = 5 dBm
            }
        }
        val btnBulk = Button(this).apply {
            text = "BULK MODE"
            setOnClickListener {
                powerSlider.progress = 19 // 1 + 19 = 20 dBm
            }
        }
        modeLayout.addView(btnSales)
        modeLayout.addView(btnBulk)
        layout.addView(modeLayout)

        // 4. Start/Stop Scan Button
        scanButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(0, 40, 0, 0)
            }
            text = "START CHECKOUT SCAN"
            setOnClickListener { toggleScan() }
        }
        layout.addView(scanButton)

        // 5. Inventory Mode Button
        inventoryButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(0, 20, 0, 0)
            }
            text = "INVENTORY MODE"
            setOnClickListener {
                checkAdminPassword {
                    startActivity(Intent(this@MainActivity, InventoryActivity::class.java))
                }
            }
        }
        layout.addView(inventoryButton)

        // 6. Track Item Button
        trackButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(0, 20, 0, 0)
            }
            text = "TRACK ITEM"
            setOnClickListener {
                checkAdminPassword {
                    startActivity(Intent(this@MainActivity, TrackItemActivity::class.java))
                }
            }
        }
        layout.addView(trackButton)

        // 7. Manage Items Button
        manageButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(0, 20, 0, 0)
            }
            text = "MANAGE ITEMS"
            setOnClickListener {
                checkAdminPassword {
                    startActivity(Intent(this@MainActivity, AddEditProductActivity::class.java))
                }
            }
        }
        layout.addView(manageButton)

        // Batch Mapping Button
        batchButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(0, 20, 0, 0)
            }
            text = "BATCH MAPPING"
            setOnClickListener {
                checkAdminPassword {
                    val intent = Intent(this@MainActivity, BatchMappingActivity::class.java).apply {
                        putExtra("VARIATION_ID", "EFW4VSFC72IRRT27U6DC6CG5") // Earring A ID
                        putExtra("PRODUCT_NAME", "Earring A")
                    }
                    startActivity(intent)
                }
            }
        }
        layout.addView(batchButton)

        // Manage Registered Tags (Clear Mappings) Button
        val manageTagsButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(0, 20, 0, 0)
            }
            text = "MANAGE REGISTERED TAGS"
            setOnClickListener {
                checkAdminPassword {
                    startActivity(Intent(this@MainActivity, ClearMappingsActivity::class.java))
                }
            }
        }
        layout.addView(manageTagsButton)

        // Printer Test Button
        val testPrintButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(0, 20, 0, 0)
            }
            text = "TEST PRINTER"
            setOnClickListener {
                if (USE_NETWORK_PRINTER) {
                    Thread {
                        val success = XPrinterUtils.printReceiptViaIP(PRINTER_IP, PRINTER_PORT, "Test Network Print\nRFID Checkout App\nReady via IP: $PRINTER_IP\n\n\n")
                        runOnUiThread {
                            textView.text = if (success) "Network Print Success!" else "Network Print Failed! Check IP: $PRINTER_IP"
                        }
                    }.start()
                } else {
                    val device = XPrinterUtils.findDeviceByName(this@MainActivity, "XP-Printer")
                    if (device != null) {
                        Thread {
                            XPrinterUtils.printReceipt(device, "Test Bluetooth Print\nRFID Checkout App\nReady to Print!\n\n\n")
                        }.start()
                        textView.text = "Attempting to print test page..."
                    } else {
                        textView.text = "Printer 'XP-Printer' not found.\nEnsure it is paired in settings."
                    }
                }
            }
        }
        layout.addView(testPrintButton)

        // 8. Action Buttons (Clear, Pay)
        clearButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(0, 20, 0, 0)
            }
            text = "CLEAR CART"
            setOnClickListener { clearOrder() }
        }
        layout.addView(clearButton)

        juiceButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(0, 40, 0, 0)
            }
            text = "PAY BY JUICE"
            isEnabled = false
            textSize = 18f
            setOnClickListener { checkout("Juice") }
        }

        cashButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(0, 20, 0, 0)
            }
            text = "PAY BY CASH"
            isEnabled = false
            textSize = 18f
            setOnClickListener { checkout("Cash") }
        }

        layout.addView(juiceButton)
        layout.addView(cashButton)

        scrollView.addView(layout)
        setContentView(scrollView)

        rfidManager = RFIDManager()

        // Initialize Square Client
        squareClient = SquareClient.builder()
            .environment(Environment.PRODUCTION)
            .token(BuildConfig.SQUARE_ACCESS_TOKEN)
            .build()

        loadCatalog()

        val ready = try {
            rfidManager.initReader()
        } catch (e: Throwable) {
            Log.e("RFID", "RFID Driver error", e)
            false
        }

        if (ready) {
            runOnUiThread {
                if (textView.text.contains("Initializing")) {
                    textView.text = "Reader Ready ✅\nPress START to scan items."
                }
            }
        } else {
            runOnUiThread {
                textView.text = "Reader Init Failed ❌\n(Driver missing or hardware error)"
            }
        }
    }

    private fun checkAdminPassword(onSuccess: () -> Unit) {
        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD

        AlertDialog.Builder(this)
            .setTitle("Admin Access")
            .setMessage("Enter password to continue:")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                if (input.text.toString() == "0210") {
                    onSuccess()
                } else {
                    Toast.makeText(this, "Incorrect Password", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun toggleScan() {
        if (isScanning) {
            rfidManager.stopScan()
            isScanning = false
            scanButton.text = "START CHECKOUT SCAN"
            textView.text = "Scan Paused.\nCart ready for payment."
        } else {
            isScanning = true
            scanButton.text = "STOP SCAN"
            textView.text = "Scanning... Bring tags close."
            rfidManager.startScan { epc ->
                Log.d("RFID_SCAN", "Incoming EPC from Hardware: '$epc'")
                if (!activeTags.contains(epc)) {
                    activeTags.add(epc)
                    onTagScanned(epc)

                    Handler(Looper.getMainLooper()).postDelayed({
                        activeTags.remove(epc)
                    }, 2000)
                }
            }
        }
    }

    private fun clearOrder() {
        CheckoutCart.clear()
        activeTags.clear()
        runOnUiThread {
            updateCartUI()
            textView.text = "Cart Cleared.\nPress START to scan new items."
        }
    }

    private fun loadCatalog() {
        Thread {
            try {
                Log.d("CATALOG", "Loading catalog...")
                val objects = squareClient.catalog().list()

                objects.forEach { obj ->
                    try {
                        if (obj == null) return@forEach

                        obj.getItem().ifPresent { catalogObjectItem ->
                            catalogObjectItem.getItemData().ifPresent { catalogItem ->
                                val name = catalogItem.getName().orElse("Unknown")
                                catalogItem.getVariations().ifPresent { variations ->
                                    variations.forEach { variationObj ->
                                        variationObj.getItemVariation().ifPresent { variation ->
                                            val id = variation.getId()
                                            variation.getItemVariationData().ifPresent { data ->
                                                var priceMoney = data.getPriceMoney().orElse(null)
                                                if (priceMoney == null) {
                                                    data.getLocationOverrides().ifPresent { overrides ->
                                                        val myLocationOverride = overrides.find { it.getLocationId().orElse("") == BuildConfig.SQUARE_LOCATION_ID }
                                                        priceMoney = myLocationOverride?.getPriceMoney()?.orElse(null)
                                                    }
                                                }
                                                val price = priceMoney?.getAmount()?.orElse(0L) ?: 0L
                                                CatalogRepository.store(CatalogRepository.CatalogItem(id, name, price))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("CATALOG", "Error parsing object", e)
                    }
                }
                Log.d("CATALOG", "Catalog loaded")
            } catch (e: Exception) {
                Log.e("CATALOG", "Load failed", e)
            }
        }.start()
    }

    private fun onTagScanned(epc: String) {
        if (!ScanFilter.shouldProcess(epc)) return

        lifecycleScope.launch {
            val product = EpcRepository.getProduct(epc)
            if (product != null) {
                CheckoutCart.addItem(product.variationId)
                runOnUiThread { updateCartUI() }
            } else {
                runOnUiThread {
                    textView.text = "Unrecognized Tag:\n$epc"
                }
            }
        }
    }

    private fun updateCartUI() {
        val items = CheckoutCart.getItems()
        val cartText = StringBuilder("🛒 Local Cart:\n\n")
        var totalRs = 0.0
        
        if (items.isEmpty()) {
            cartText.append("Empty")
        } else {
            items.forEach { item ->
                val product = CatalogRepository.get(item.catalogId)
                if (product != null) {
                    val priceAmount = product.price / 100.0
                    val itemTotal = priceAmount * item.quantity
                    totalRs += itemTotal
                    val line = "${product.name} x${item.quantity} - Rs %.2f".format(itemTotal)
                    cartText.append("• $line\n")
                } else {
                    cartText.append("• Unknown (${item.catalogId}) x${item.quantity}\n")
                }
            }
            cartText.append("\nTotal: Rs %.2f".format(totalRs))
        }

        runOnUiThread {
            textView.text = cartText.toString()
            juiceButton.isEnabled = items.isNotEmpty()
            cashButton.isEnabled = items.isNotEmpty()
        }
    }

    private fun checkout(method: String) {
        val items = CheckoutCart.getItems()
        if (items.isEmpty()) return
        createSquareOrder(items, method)
    }

    private fun createSquareOrder(items: List<CheckoutCart.CartItem>, method: String) {
        Thread {
            try {
                runOnUiThread { 
                    textView.text = "Processing $method Checkout..."
                    juiceButton.isEnabled = false
                    cashButton.isEnabled = false
                }
                
                val lineItems = items.map {
                    val product = CatalogRepository.get(it.catalogId)
                    val builder = OrderLineItem.builder()
                        .quantity(it.quantity.toString())
                        .catalogObjectId(it.catalogId)
                    if (product != null && product.price > 0) {
                         val basePriceMoney = Money.builder()
                            .amount(product.price)
                            .currency(Currency.MUR)
                            .build()
                        builder.basePriceMoney(basePriceMoney)
                    }
                    builder.build()
                }

                val order = Order.builder()
                    .locationId(BuildConfig.SQUARE_LOCATION_ID)
                    .lineItems(lineItems)
                    .build()

                val body = CreateOrderRequest.builder()
                    .order(order)
                    .idempotencyKey(UUID.randomUUID().toString())
                    .build()

                val response = squareClient.orders().create(body)
                val createdOrder = response.getOrder().orElse(null)
                val orderId = createdOrder?.getId()?.orElse(null)
                val totalAmount = createdOrder?.getNetAmountDueMoney()?.flatMap { it.getAmount() }?.orElse(0L) ?: 0L
                
                if (orderId != null) {
                    // Record as cash in Square for both manual methods
                    SquareOrderService.createCashPayment(orderId, totalAmount) { success, paymentResult ->
                        if (success) {
                            handlePaymentSuccess(method, totalAmount)
                        } else {
                            runOnUiThread {
                                textView.text = "Payment Error: $paymentResult"
                                juiceButton.isEnabled = true
                                cashButton.isEnabled = true
                            }
                        }
                    }
                } else {
                    throw Exception("Failed to create order")
                }

            } catch (e: SquareApiException) {
                runOnUiThread {
                    textView.text = "Order Error: ${e.message}"
                    juiceButton.isEnabled = true
                    cashButton.isEnabled = true
                }
            } catch (e: Exception) {
                runOnUiThread {
                    textView.text = "Checkout Failed: ${e.message}"
                    juiceButton.isEnabled = true
                    cashButton.isEnabled = true
                }
            }
        }.start()
    }

    private fun handlePaymentSuccess(method: String, amount: Long = 0) {
        val items = CheckoutCart.getItems().toList()
        val totalAmount = if (amount > 0) amount else (items.sumOf {
            (CatalogRepository.get(it.catalogId)?.price ?: 0L) * it.quantity
        })

        // 1. Print Receipt
        printReceipt(method, totalAmount, items)

        // 2. Clear State
        CheckoutCart.clear()
        activeTags.clear()
        runOnUiThread {
            val amountStr = if (totalAmount > 0) " (Rs %.2f)".format(totalAmount / 100.0) else ""
            textView.text = "Success! ✅\nPaid with $method$amountStr.\n\nReceipt printed.\nThank you!"
            juiceButton.isEnabled = false
            cashButton.isEnabled = false
            scanButton.text = "START CHECKOUT SCAN"
            isScanning = false
            rfidManager.stopScan()
        }
    }

    private fun printReceipt(method: String, amount: Long, items: List<CheckoutCart.CartItem>) {
        val receipt = StringBuilder()
        receipt.append("\n      RFID CHECKOUT\n")
        receipt.append("--------------------------------\n")
        receipt.append("DATE: ${SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())}\n")
        receipt.append("METHOD: $method\n")
        receipt.append("--------------------------------\n")

        items.forEach { item ->
            val product = CatalogRepository.get(item.catalogId)
            if (product != null) {
                val price = product.price / 100.0
                receipt.append("${product.name}\n")
                receipt.append("  ${item.quantity} x Rs %.2f = Rs %.2f\n".format(price, price * item.quantity))
            }
        }

        receipt.append("--------------------------------\n")
        receipt.append("TOTAL: Rs %.2f\n".format(amount / 100.0))
        receipt.append("--------------------------------\n")
        receipt.append("     THANK YOU!\n\n\n\n")

        Thread {
            val openDrawer = (method == "Cash")
            if (USE_NETWORK_PRINTER) {
                XPrinterUtils.printReceiptViaIP(PRINTER_IP, PRINTER_PORT, receipt.toString(), openDrawer)
            } else {
                val device = XPrinterUtils.findDeviceByName(this, "XP-Printer")
                if (device != null) {
                    XPrinterUtils.printReceipt(device, receipt.toString(), openDrawer)
                }
            }
        }.start()
    }
}
