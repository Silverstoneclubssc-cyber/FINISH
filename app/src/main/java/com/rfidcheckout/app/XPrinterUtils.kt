package com.rfidcheckout.app

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

object XPrinterUtils {
    private val PRINTER_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB") // Standard SPP UUID
    private const val TAG = "XPrinter"

    @SuppressLint("MissingPermission")
    fun findDeviceByName(context: Context, name: String): BluetoothDevice? {
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = bluetoothManager.adapter
        return adapter?.bondedDevices?.find { it.name == name }
    }

    @SuppressLint("MissingPermission")
    fun printReceipt(device: BluetoothDevice, content: String, shouldOpenDrawer: Boolean = true): Boolean {
        var socket: BluetoothSocket? = null
        var outputStream: OutputStream? = null
        return try {
            socket = device.createRfcommSocketToServiceRecord(PRINTER_UUID)
            socket.connect()
            outputStream = socket.outputStream

            sendPrintData(outputStream, content, shouldOpenDrawer)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Bluetooth Print failed: ${e.message}", e)
            false
        } finally {
            try {
                outputStream?.close()
                socket?.close()
            } catch (e: Exception) {
                Log.e(TAG, "Error closing printer connection", e)
            }
        }
    }

    fun printReceiptViaIP(ip: String, port: Int = 9100, content: String, shouldOpenDrawer: Boolean = true): Boolean {
        var socket: Socket? = null
        var outputStream: OutputStream? = null
        return try {
            socket = Socket()
            socket.connect(InetSocketAddress(ip, port), 5000) // 5s timeout
            outputStream = socket.getOutputStream()

            sendPrintData(outputStream, content, shouldOpenDrawer)
            true
        } catch (e: Exception) {
            Log.e(TAG, "IP Print failed: ${e.message}", e)
            false
        } finally {
            try {
                outputStream?.close()
                socket?.close()
            } catch (e: Exception) {
                Log.e(TAG, "Error closing network printer connection", e)
            }
        }
    }

    private fun sendPrintData(outputStream: OutputStream, content: String, shouldOpenDrawer: Boolean) {
        // ESC/POS Commands
        val initPrinter = byteArrayOf(0x1B, 0x40)          // ESC @ (Initialize)
        val centerAlign = byteArrayOf(0x1B, 0x61, 0x01)     // ESC a 1 (Center)
        val openDrawer = byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFF.toByte()) // ESC p m t1 t2 (Kick Drawer)
        val partialCut = byteArrayOf(0x1D, 0x56, 0x42, 0x00) // GS V B 0 (Partial Cut)
        val disableBeep = byteArrayOf(0x1B, 0x63, 0x33, 0x00) // Disable beep

        // 1. Try to disable buzzer
        outputStream.write(disableBeep)
        
        // 2. Open Drawer if requested
        if (shouldOpenDrawer) {
            outputStream.write(openDrawer)
        }
        
        // 3. Initialize and Print Content
        outputStream.write(initPrinter)
        outputStream.write(centerAlign)
        outputStream.write(content.toByteArray(Charsets.UTF_8))
        
        // 4. Feed lines
        outputStream.write(byteArrayOf(0x0A, 0x0A, 0x0A, 0x0A, 0x0A)) // Feed lines
        
        // 5. Cut
        outputStream.write(partialCut)

        outputStream.flush()
    }
}
