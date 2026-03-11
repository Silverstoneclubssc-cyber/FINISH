package com.rfidcheckout.app.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object EpcRepository {
    private var database: AppDatabase? = null
    private val epcMap = mutableMapOf<String, EpcProductMapping>()

    fun init(context: Context) {
        database = AppDatabase.getInstance(context)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dbMappings = getDao().getAllMappings()
                synchronized(epcMap) {
                    dbMappings.forEach { mapping ->
                        epcMap[mapping.epc] = mapping
                    }
                }
                Log.d("EPC_REPO", "Loaded ${dbMappings.size} mappings.")
            } catch (e: Exception) {
                Log.e("EPC_REPO", "Init failed", e)
            }
        }
    }

    private fun getDao(): EpcMappingDao = database?.epcMappingDao() 
        ?: throw IllegalStateException("EpcRepository not initialized.")

    /**
     * Adds or updates a mapping. 
     * Note: Order is EPC, VariationID, Name to match Square structure.
     */
    suspend fun addMapping(epc: String, variationId: String, name: String, sku: String? = null) {
        val upperEpc = epc.trim().uppercase()
        val mapping = EpcProductMapping(
            epc = upperEpc,
            variationId = variationId.trim(),
            name = name.trim(),
            sku = sku
        )
        getDao().insert(mapping)
        synchronized(epcMap) {
            epcMap[upperEpc] = mapping
        }
        Log.d("EPC_REPO", "Mapped $upperEpc to $name ($variationId)")
    }

    suspend fun deleteMapping(epc: String) {
        val upperEpc = epc.trim().uppercase()
        getDao().deleteByEpc(upperEpc)
        synchronized(epcMap) {
            epcMap.remove(upperEpc)
        }
    }

    fun getProduct(epc: String): EpcProductMapping? {
        return synchronized(epcMap) { epcMap[epc.trim().uppercase()] }
    }

    fun getAllMappings(): List<EpcProductMapping> {
        return synchronized(epcMap) { epcMap.values.toList() }
    }
}
