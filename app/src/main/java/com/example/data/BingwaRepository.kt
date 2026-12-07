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

    suspend fun ensureSms188Catalog(settingsRepository: SettingsRepository) {
        val settings = settingsRepository.getCurrentSettings()
        if (!settings.smsGiftV2Migrated) {
            val allRules = bundleRuleDao.observeAllRules().first()
            allRules.filter { rule ->
                rule.category.equals("SMS", ignoreCase = true) && (
                    rule.ussdBaseCode == "*180*5#" ||
                        rule.ussdStepSequence.startsWith("4,") ||
                        rule.ussdStepSequence.startsWith("5,")
                    )
            }.forEach { legacyRule ->
                val (updatedName, updatedSteps) = when (legacyRule.priceKes) {
                    5 -> "20 SMS • Daily" to "8,1,1,{PHONE},2"
                    10 -> "200 SMS • Daily" to "8,1,2,{PHONE},2"
                    20 -> "Unlimited SMS • Daily" to "8,1,3,{PHONE},2"
                    100 -> "1,500 SMS • Monthly" to "8,3,1,{PHONE},2"
                    200 -> "3,500 SMS • Monthly" to "8,3,2,{PHONE},2"
                    else -> {
                        val rewritten = when {
                            legacyRule.ussdStepSequence.startsWith("4,") ->
                                "8," + legacyRule.ussdStepSequence.removePrefix("4,")
                            legacyRule.ussdStepSequence.startsWith("5,") ->
                                "8,1," + legacyRule.ussdStepSequence.removePrefix("5,")
                            else -> legacyRule.ussdStepSequence
                        }.let { seq ->
                            if (seq.endsWith(",{PHONE},1")) seq.removeSuffix(",1") + ",2" else seq
                        }
                        legacyRule.bundleName to rewritten
                    }
                }
                bundleRuleDao.updateRule(
                    legacyRule.copy(
                        bundleName = updatedName,
                        ussdBaseCode = "*188#",
                        ussdStepSequence = updatedSteps,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            val existingSmsPrices = bundleRuleDao.observeAllRules().first()
                .filter { it.category.equals("SMS", ignoreCase = true) }
                .map { it.priceKes }
                .toSet()
            val toAdd = DefaultBundleCatalog.createSmsDefaults().filter { it.priceKes !in existingSmsPrices }
            if (toAdd.isNotEmpty()) {
                bundleRuleDao.insertRules(toAdd)
            }
            settingsRepository.markSmsGiftV2Migrated()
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
