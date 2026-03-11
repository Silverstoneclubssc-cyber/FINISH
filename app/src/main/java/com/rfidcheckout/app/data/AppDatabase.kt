package com.rfidcheckout.app.data

import android.content.Context
import androidx.room.*

@Entity(tableName = "epc_product_mapping")
data class EpcProductMapping(
    @PrimaryKey val epc: String,
    val variationId: String,
    val name: String,
    val sku: String? = null
)

@Dao
interface EpcMappingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(mapping: EpcProductMapping)

    @Query("SELECT * FROM epc_product_mapping WHERE epc = :epc LIMIT 1")
    suspend fun getMapping(epc: String): EpcProductMapping?

    @Query("SELECT * FROM epc_product_mapping")
    suspend fun getAllMappings(): List<EpcProductMapping>

    @Query("DELETE FROM epc_product_mapping WHERE epc = :epc")
    suspend fun deleteByEpc(epc: String)

    @Query("DELETE FROM epc_product_mapping WHERE name = :productName")
    suspend fun deleteByProductName(productName: String)
}

@Database(entities = [EpcProductMapping::class], version = 3)
abstract class AppDatabase : RoomDatabase() {
    abstract fun epcMappingDao(): EpcMappingDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java, "rfidcheckout.db"
                )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build().also { INSTANCE = it }
            }
    }
}
