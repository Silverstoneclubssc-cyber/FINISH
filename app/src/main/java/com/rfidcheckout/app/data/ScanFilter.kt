package com.rfidcheckout.app.data

object ScanFilter {

    private var lastEpc: String? = null
    private var lastScanTime = 0L

    private const val COOLDOWN_MS = 2000 // 2 seconds

    fun shouldProcess(epc: String): Boolean {
        val now = System.currentTimeMillis()

        if (epc == lastEpc && now - lastScanTime < COOLDOWN_MS) {
            return false
        }

        lastEpc = epc
        lastScanTime = now
        return true
    }
}
