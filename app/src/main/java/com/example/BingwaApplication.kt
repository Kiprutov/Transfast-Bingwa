package com.example

import android.app.Application
import com.example.data.BingwaDatabase
import com.example.data.BingwaRepository
import com.example.data.SettingsRepository
import com.example.engine.AutomationNotifier
import com.example.engine.UssdAutomationEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BingwaApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: BingwaDatabase by lazy { BingwaDatabase.getInstance(this) }
    val repository: BingwaRepository by lazy {
        BingwaRepository(
            database.bundleRuleDao(),
            database.purchaseOrderDao(),
            database.automationLogDao()
        )
    }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val notifier: AutomationNotifier by lazy { AutomationNotifier(this) }
    val engine: UssdAutomationEngine by lazy {
        UssdAutomationEngine(
            context = this,
            repository = repository,
            settingsRepository = settingsRepository,
            notifier = notifier
        )
    }

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
        appScope.launch {
            repository.ensureDefaultCatalog()
            repository.ensurePatamorePresets(settingsRepository)
            repository.ensureSms188Catalog(settingsRepository)
        }
    }
}
