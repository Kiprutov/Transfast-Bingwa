package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class BingwaRepository(
    private val bundleRuleDao: BundleRuleDao,
    private val purchaseOrderDao: PurchaseOrderDao,
    private val automationLogDao: AutomationLogDao
) {
    val allRules: Flow<List<BundleRuleEntity>> = bundleRuleDao.observeAllRules()
    val allOrders: Flow<List<PurchaseOrderEntity>> = purchaseOrderDao.observeAllOrders()
    val activeQueue: Flow<List<PurchaseOrderEntity>> = purchaseOrderDao.observeActiveQueue()
    val recentLogs: Flow<List<AutomationLogEntity>> = automationLogDao.observeRecentLogs()

    suspend fun ensureDefaultCatalog() {
        if (bundleRuleDao.getRuleCount() == 0) {
            bundleRuleDao.insertRules(DefaultBundleCatalog.createDefaults())
        }
    }

    suspend fun ensurePatamorePresets(settingsRepository: SettingsRepository) {
        val settings = settingsRepository.getCurrentSettings()
        if (!settings.patamoreSeeded) {
            val currentRules = bundleRuleDao.observeAllRules().first()
            val hasPatamore = currentRules.any { it.category.equals("Patamore", ignoreCase = true) }
            if (!hasPatamore) {
                bundleRuleDao.insertRules(DefaultBundleCatalog.createPatamoreDefaults())
            }
            settingsRepository.markPatamoreSeeded()
        }
    }

    suspend fun resetDefaultCatalog() {
        bundleRuleDao.clearAllRules()
        bundleRuleDao.insertRules(DefaultBundleCatalog.createDefaults())
        log(LogLevel.INFO, "CATALOG", "Restored default Safaricom *180*5# & Patamore bundle catalog.")
    }

    suspend fun saveRule(rule: BundleRuleEntity): Long {
        val updated = rule.copy(updatedAt = System.currentTimeMillis())
        return bundleRuleDao.insertRule(updated)
    }

    suspend fun toggleRuleActive(rule: BundleRuleEntity, active: Boolean) {
        bundleRuleDao.updateRule(rule.copy(isActive = active, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteRule(id: Long) {
        bundleRuleDao.deleteRuleById(id)
    }

    suspend fun findActiveRuleByPrice(priceKes: Int): BundleRuleEntity? =
        bundleRuleDao.findActiveRuleByPrice(priceKes)

    suspend fun findRuleById(id: Long): BundleRuleEntity? =
        bundleRuleDao.findById(id)

    suspend fun findOrderByMpesaCode(mpesaCode: String): PurchaseOrderEntity? =
        purchaseOrderDao.findByMpesaCode(mpesaCode)

    suspend fun findOrderById(id: Long): PurchaseOrderEntity? =
        purchaseOrderDao.findById(id)

    suspend fun enqueueOrderIfUnique(order: PurchaseOrderEntity): Long {
        return purchaseOrderDao.insertOrderIgnoreDuplicate(order)
    }

    suspend fun updateOrder(order: PurchaseOrderEntity) {
        purchaseOrderDao.updateOrder(order.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun findNextExecutableOrder(nowMillis: Long): PurchaseOrderEntity? =
        purchaseOrderDao.findNextExecutableOrder(nowMillis)

    suspend fun recoverStuckProcessingOrders(): Int {
        val stuck = purchaseOrderDao.findStuckProcessingOrders()
        val now = System.currentTimeMillis()
        stuck.forEach { order ->
            purchaseOrderDao.updateOrder(
                order.copy(
                    status = OrderStatus.RETRY_WAITING,
                    nextRetryAt = now + 5_000L,
                    errorReason = "Recovered after service restart",
                    updatedAt = now
                )
            )
        }
        return stuck.size
    }

    suspend fun log(level: LogLevel, tag: String, message: String, orderId: Long? = null) {
        automationLogDao.insertLog(
            AutomationLogEntity(
                orderId = orderId,
                level = level,
                tag = tag,
                message = message,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearLogs() {
        automationLogDao.clearAllLogs()
    }
}
