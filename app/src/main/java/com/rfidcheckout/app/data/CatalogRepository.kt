package com.rfidcheckout.app.data

object CatalogRepository {

    data class CatalogItem(
        val id: String,
        val name: String,
        val price: Long
    )

    private val items = mutableMapOf<String, CatalogItem>()

    fun store(item: CatalogItem) {
        items[item.id] = item
    }

    fun get(id: String): CatalogItem? = items[id]
}
