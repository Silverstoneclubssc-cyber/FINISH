package com.rfidcheckout.app.checkout

object CheckoutCart {

    data class CartItem(
        val catalogId: String,
        var quantity: Int = 1
    )

    private val items = mutableMapOf<String, CartItem>()

    fun addItem(catalogId: String) {
        val existing = items[catalogId]
        if (existing != null) {
            existing.quantity++
        } else {
            items[catalogId] = CartItem(catalogId)
        }
    }

    fun getItems(): List<CartItem> = items.values.toList()

    fun clear() {
        items.clear()
    }
}
