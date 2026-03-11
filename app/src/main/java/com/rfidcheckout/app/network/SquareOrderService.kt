package com.rfidcheckout.app.network

import android.util.Log
import com.rfidcheckout.app.BuildConfig
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

object SquareOrderService {

    private val ACCESS_TOKEN = BuildConfig.SQUARE_ACCESS_TOKEN
    private val LOCATION_ID = BuildConfig.SQUARE_LOCATION_ID

    private val client = OkHttpClient()

    fun createOrder(
        variationId: String,
        quantity: Int = 1,
        price: Long? = null,
        onResult: (Boolean, String) -> Unit
    ) {
        val lineItem = JSONObject()
        lineItem.put("catalog_object_id", variationId)
        lineItem.put("quantity", quantity.toString())

        if (price != null && price > 0) {
            val money = JSONObject()
            money.put("amount", price)
            money.put("currency", "MUR")
            lineItem.put("base_price_money", money)
        }

        val lineItemsArray = JSONArray()
        lineItemsArray.put(lineItem)

        val orderObject = JSONObject()
        orderObject.put("location_id", LOCATION_ID)
        orderObject.put("line_items", lineItemsArray)

        val requestJson = JSONObject()
        requestJson.put("idempotency_key", UUID.randomUUID().toString())
        requestJson.put("order", orderObject)

        val body = requestJson.toString().toRequestBody("application/json".toMediaType())

        val request = Request.Builder()
            .url("https://connect.squareup.com/v2/orders")
            .addHeader("Authorization", "Bearer $ACCESS_TOKEN")
            .addHeader("Content-Type", "application/json")
            .addHeader("Square-Version", "2025-10-16")
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                onResult(false, e.message ?: "Network error")
            }

            override fun onResponse(call: Call, response: Response) {
                val result = response.body?.string() ?: ""
                Log.e("SQUARE_RESPONSE", "code=${response.code}")
                Log.e("SQUARE_RESPONSE", result)
                onResult(response.isSuccessful, result)
            }
        })
    }

    fun createCashPayment(
        orderId: String,
        amount: Long,
        onResult: (Boolean, String) -> Unit
    ) {
        Log.d("SQUARE_PAYMENT", "Creating CASH payment for Order: $orderId, Amount: $amount")

        val paymentObject = JSONObject()
        paymentObject.put("source_id", "CASH")
        paymentObject.put("idempotency_key", UUID.randomUUID().toString())
        paymentObject.put("order_id", orderId)
        paymentObject.put("location_id", LOCATION_ID)
        paymentObject.put("autocomplete", true)

        val amountMoney = JSONObject()
        amountMoney.put("amount", amount)
        amountMoney.put("currency", "MUR")
        paymentObject.put("amount_money", amountMoney)

        // REQUIRED for cash payments in the Payments API:
        // This is the fix for "CASH source requires cash_details"
        val cashDetails = JSONObject()
        val buyerSuppliedMoney = JSONObject()
        buyerSuppliedMoney.put("amount", amount) // MUST match amount_money
        buyerSuppliedMoney.put("currency", "MUR")
        cashDetails.put("buyer_supplied_money", buyerSuppliedMoney)
        
        paymentObject.put("cash_details", cashDetails)

        val body = paymentObject.toString().toRequestBody("application/json".toMediaType())
        Log.d("SQUARE_PAYMENT", "Request Payload: ${paymentObject.toString()}")

        val request = Request.Builder()
            .url("https://connect.squareup.com/v2/payments")
            .addHeader("Authorization", "Bearer $ACCESS_TOKEN")
            .addHeader("Content-Type", "application/json")
            .addHeader("Square-Version", "2025-10-16")
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                onResult(false, e.message ?: "Network error")
            }

            override fun onResponse(call: Call, response: Response) {
                val result = response.body?.string() ?: ""
                Log.e("SQUARE_PAYMENT_RES", "code=${response.code}")
                Log.e("SQUARE_PAYMENT_RES", result)
                onResult(response.isSuccessful, result)
            }
        })
    }
}
