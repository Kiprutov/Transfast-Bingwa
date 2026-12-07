package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "bingwa_settings")

data class AutomationSettings(
    val serviceEnabled: Boolean = false,
    val dryRunMode: Boolean = false,
    val targetSimSlot: Int = -1, // -1 = Default/Auto, 0 = SIM 1, 1 = SIM 2
    val interUssdCooldownSec: Int = 4,
    val maxAutoRetries: Int = 3,
    val retryBaseDelaySec: Int = 12,
    val ussdTimeoutSec: Int = 35,
    val autoStartOnBoot: Boolean = true,
    val autoDismissUssdDialog: Boolean = true,
    val allowedSenders: String = "MPESA,M-PESA,SAFARICOM",
    val defaultUssdRoot: String = "*180*5#",
    val serviceStartedAtMillis: Long = 0L,
    val commissionRatePercent: Double = 8.0,
    val airtimeBalanceKes: Double? = null,
    val balanceUpdatedAtMillis: Long = 0L,
    val lastBalanceMessage: String = "",
    val patamoreSeeded: Boolean = false
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
        val DRY_RUN_MODE = booleanPreferencesKey("dry_run_mode")
        val TARGET_SIM_SLOT = intPreferencesKey("target_sim_slot")
        val INTER_USSD_COOLDOWN_SEC = intPreferencesKey("inter_ussd_cooldown_sec")
        val MAX_AUTO_RETRIES = intPreferencesKey("max_auto_retries")
        val RETRY_BASE_DELAY_SEC = intPreferencesKey("retry_base_delay_sec")
        val USSD_TIMEOUT_SEC = intPreferencesKey("ussd_timeout_sec")
        val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
        val AUTO_DISMISS_USSD = booleanPreferencesKey("auto_dismiss_ussd")
        val ALLOWED_SENDERS = stringPreferencesKey("allowed_senders")
        val DEFAULT_USSD_ROOT = stringPreferencesKey("default_ussd_root")
        val SERVICE_STARTED_AT = longPreferencesKey("service_started_at")
        val COMMISSION_RATE_PERCENT = doublePreferencesKey("commission_rate_percent")
        val AIRTIME_BALANCE_KES = doublePreferencesKey("airtime_balance_kes")
        val BALANCE_UPDATED_AT = longPreferencesKey("balance_updated_at")
        val LAST_BALANCE_MESSAGE = stringPreferencesKey("last_balance_message")
        val PATAMORE_SEEDED = booleanPreferencesKey("patamore_seeded")
    }

    val settingsFlow: Flow<AutomationSettings> = context.settingsDataStore.data.map { prefs ->
        AutomationSettings(
            serviceEnabled = prefs[Keys.SERVICE_ENABLED] ?: false,
            dryRunMode = prefs[Keys.DRY_RUN_MODE] ?: false,
            targetSimSlot = prefs[Keys.TARGET_SIM_SLOT] ?: -1,
            interUssdCooldownSec = prefs[Keys.INTER_USSD_COOLDOWN_SEC] ?: 4,
            maxAutoRetries = prefs[Keys.MAX_AUTO_RETRIES] ?: 3,
            retryBaseDelaySec = prefs[Keys.RETRY_BASE_DELAY_SEC] ?: 12,
            ussdTimeoutSec = prefs[Keys.USSD_TIMEOUT_SEC] ?: 35,
            autoStartOnBoot = prefs[Keys.AUTO_START_ON_BOOT] ?: true,
            autoDismissUssdDialog = prefs[Keys.AUTO_DISMISS_USSD] ?: true,
            allowedSenders = prefs[Keys.ALLOWED_SENDERS] ?: "MPESA,M-PESA,SAFARICOM",
            defaultUssdRoot = prefs[Keys.DEFAULT_USSD_ROOT] ?: "*180*5#",
            serviceStartedAtMillis = prefs[Keys.SERVICE_STARTED_AT] ?: 0L,
            commissionRatePercent = prefs[Keys.COMMISSION_RATE_PERCENT] ?: 8.0,
            airtimeBalanceKes = prefs[Keys.AIRTIME_BALANCE_KES],
            balanceUpdatedAtMillis = prefs[Keys.BALANCE_UPDATED_AT] ?: 0L,
            lastBalanceMessage = prefs[Keys.LAST_BALANCE_MESSAGE] ?: "",
            patamoreSeeded = prefs[Keys.PATAMORE_SEEDED] ?: false
        )
    }

    suspend fun getCurrentSettings(): AutomationSettings = settingsFlow.first()

    suspend fun setServiceEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SERVICE_ENABLED] = enabled
            if (enabled) {
                prefs[Keys.SERVICE_STARTED_AT] = System.currentTimeMillis()
            } else {
                prefs[Keys.SERVICE_STARTED_AT] = 0L
            }
        }
    }

    suspend fun setDryRunMode(dryRun: Boolean) {
        context.settingsDataStore.edit { it[Keys.DRY_RUN_MODE] = dryRun }
    }

    suspend fun setTargetSimSlot(slot: Int) {
        context.settingsDataStore.edit { it[Keys.TARGET_SIM_SLOT] = slot }
    }

    suspend fun setInterUssdCooldownSec(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.INTER_USSD_COOLDOWN_SEC] = seconds.coerceIn(1, 30) }
    }

    suspend fun setMaxAutoRetries(retries: Int) {
        context.settingsDataStore.edit { it[Keys.MAX_AUTO_RETRIES] = retries.coerceIn(0, 10) }
    }

    suspend fun setRetryBaseDelaySec(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.RETRY_BASE_DELAY_SEC] = seconds.coerceIn(5, 120) }
    }

    suspend fun setUssdTimeoutSec(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.USSD_TIMEOUT_SEC] = seconds.coerceIn(15, 90) }
    }

    suspend fun setAutoStartOnBoot(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_START_ON_BOOT] = enabled }
    }

    suspend fun setAutoDismissUssdDialog(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_DISMISS_USSD] = enabled }
    }

    suspend fun setAllowedSenders(senders: String) {
        context.settingsDataStore.edit { it[Keys.ALLOWED_SENDERS] = senders.trim() }
    }

    suspend fun setCommissionRatePercent(percent: Double) {
        context.settingsDataStore.edit {
            it[Keys.COMMISSION_RATE_PERCENT] = percent.coerceIn(0.0, 30.0)
        }
    }

    suspend fun saveAirtimeBalance(balanceKes: Double, rawMessage: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.AIRTIME_BALANCE_KES] = balanceKes
            prefs[Keys.BALANCE_UPDATED_AT] = System.currentTimeMillis()
            prefs[Keys.LAST_BALANCE_MESSAGE] = rawMessage
        }
    }

    suspend fun markPatamoreSeeded() {
        context.settingsDataStore.edit { it[Keys.PATAMORE_SEEDED] = true }
    }
}
