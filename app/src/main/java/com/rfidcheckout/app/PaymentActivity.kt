package com.rfidcheckout.app

import android.annotation.SuppressLint
import android.os.Bundle
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity

class PaymentActivity : ComponentActivity() {

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val url = intent.getStringExtra("CHECKOUT_URL") ?: run {
            finish()
            return
        }

        val webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val nextUrl = request?.url.toString()
                Log.d("PAYMENT", "Loading URL: $nextUrl")
                
                // Detection of success or cancellation based on common Square redirect patterns
                if (nextUrl.contains("checkout-success") || nextUrl.contains("callback") || nextUrl.contains("order-complete")) {
                    setResult(RESULT_OK)
                    finish()
                    return true
                }
                return false
            }
        }

        setContentView(webView)
        webView.loadUrl(url)
    }
}
