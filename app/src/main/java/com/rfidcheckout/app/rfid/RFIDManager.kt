package com.rfidcheckout.app.rfid

import android.util.Log
import com.handheld.uhfr.UHFRManager

class RFIDManager {

    private var uhf: UHFRManager? = null
    private var scanning = false

    fun initReader(): Boolean {
        return try {
            uhf = UHFRManager.getInstance()

            if (uhf == null) {
                Log.e("RFID", "UHFRManager instance is null")
                return false
            }

            // Set Default Power to 1 dBm as requested
            setPower(1)

            Log.d("RFID", "UHFRManager initialized and ready at 1dBm.")
            true

        } catch (e: Exception) {
            Log.e("RFID", "Init failed", e)
            false
        }
    }

    fun setPower(dbm: Int) {
        try {
            uhf?.setPower(dbm, dbm)
            Log.d("RFID", "Power set to $dbm dBm")
        } catch (e: Exception) {
            Log.e("RFID", "Failed to set power", e)
        }
    }

    fun startScan(onTagRead: (String) -> Unit) {
        val manager = uhf ?: return
        if (scanning) return

        scanning = true

        Thread {
            try {
                manager.asyncStartReading()
                
                while (scanning) {
                    val tagList = manager.tagInventoryRealTime()

                    if (tagList != null && tagList.isNotEmpty()) {
                        for (tag in tagList) {
                            val epcBytes = tag.EpcId
                            val epcLen = tag.Epclen.toInt()

                            if (epcBytes != null && epcLen > 0) {
                                val epc = buildString {
                                    for (i in 0 until epcLen) {
                                        append(String.format("%02X", epcBytes[i]))
                                    }
                                }
                                Log.d("RFID_SCAN", "RAW_TAG: $epc")
                                onTagRead(epc)
                            }
                        }
                    }
                    Thread.sleep(50) 
                }
            } catch (e: Exception) {
                Log.e("RFID", "Scan error", e)
            } finally {
                manager.asyncStopReading()
                scanning = false
            }
        }.start()
    }

    fun stopScan() {
        scanning = false
    }
}
