package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BundleRuleDao {
    @Query("SELECT * FROM bundle_rules ORDER BY priceKes ASC, sortOrder ASC")
    fun observeAllRules(): Flow<List<BundleRuleEntity>>

    @Query("SELECT * FROM bundle_rules WHERE isActive = 1 AND priceKes = :priceKes ORDER BY sortOrder ASC LIMIT 1")
    suspend fun findActiveRuleByPrice(priceKes: Int): BundleRuleEntity?

    @Query("SELECT * FROM bundle_rules WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): BundleRuleEntity?

    @Query("SELECT COUNT(*) FROM bundle_rules")
    suspend fun getRuleCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: BundleRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRules(rules: List<BundleRuleEntity>)

    @Update
    suspend fun updateRule(rule: BundleRuleEntity)

    @Query("DELETE FROM bundle_rules WHERE id = :id")
    suspend fun deleteRuleById(id: Long)

    @Query("DELETE FROM bundle_rules")
    suspend fun clearAllRules()
}

@Dao
interface PurchaseOrderDao {
    @Query("SELECT * FROM purchase_orders ORDER BY createdAt DESC")
    fun observeAllOrders(): Flow<List<PurchaseOrderEntity>>

    @Query("SELECT * FROM purchase_orders WHERE status IN ('QUEUED', 'PROCESSING', 'RETRY_WAITING') ORDER BY createdAt ASC")
    fun observeActiveQueue(): Flow<List<PurchaseOrderEntity>>

    @Query("SELECT * FROM purchase_orders WHERE mpesaCode = :mpesaCode LIMIT 1")
    suspend fun findByMpesaCode(mpesaCode: String): PurchaseOrderEntity?

    @Query("SELECT * FROM purchase_orders WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): PurchaseOrderEntity?

    @Query(
        """
        SELECT * FROM purchase_orders
        WHERE status = 'QUEUED'
           OR (status = 'RETRY_WAITING' AND (nextRetryAt IS NULL OR nextRetryAt <= :nowMillis))
        ORDER BY createdAt ASC
        LIMIT 1
        """
    )
    suspend fun findNextExecutableOrder(nowMillis: Long): PurchaseOrderEntity?

    @Query("SELECT * FROM purchase_orders WHERE status = 'PROCESSING'")
    suspend fun findStuckProcessingOrders(): List<PurchaseOrderEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOrderIgnoreDuplicate(order: PurchaseOrderEntity): Long

    @Update
    suspend fun updateOrder(order: PurchaseOrderEntity)

    @Query("DELETE FROM purchase_orders WHERE id = :id")
    suspend fun deleteOrderById(id: Long)
}

@Dao
interface AutomationLogDao {
    @Query("SELECT * FROM automation_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeRecentLogs(): Flow<List<AutomationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: AutomationLogEntity)

    @Query("DELETE FROM automation_logs WHERE timestamp < :cutoffMillis")
    suspend fun pruneOldLogs(cutoffMillis: Long)

    @Query("DELETE FROM automation_logs")
    suspend fun clearAllLogs()
}
