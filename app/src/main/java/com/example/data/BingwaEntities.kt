package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

enum class OrderStatus {
    QUEUED,
    PROCESSING,
    RETRY_WAITING,
    FULFILLED,
    FAILED,
    NEEDS_PHONE,
    UNMATCHED_AMOUNT,
    CANCELLED
}

enum class LogLevel {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

enum class UssdExecutionMode {
    INTERACTIVE_MENU,
    DIRECT_SHORTCODE
}

@Entity(tableName = "bundle_rules")
data class BundleRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val priceKes: Int,
    val bundleName: String,
    val category: String = "Data",
    val ussdBaseCode: String = "*180*5#",
    val ussdStepSequence: String,
    val executionMode: UssdExecutionMode = UssdExecutionMode.INTERACTIVE_MENU,
    val autoConfirm: Boolean = true,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "purchase_orders",
    indices = [
        Index(value = ["mpesaCode"], unique = true),
        Index(value = ["status"]),
        Index(value = ["createdAt"])
    ]
)
data class PurchaseOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mpesaCode: String,
    val customerPhone: String,
    val customerName: String,
    val amountKes: Int,
    val rawMessage: String,
    val sourceChannel: String,
    val matchedRuleId: Long? = null,
    val matchedBundleName: String = "",
    val ussdStepsSnapshot: String = "",
    val status: OrderStatus = OrderStatus.QUEUED,
    val attemptCount: Int = 0,
    val maxAttempts: Int = 3,
    val nextRetryAt: Long? = null,
    val lastUssdResponse: String = "",
    val errorReason: String = "",
    val isDryRun: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

@Entity(
    tableName = "automation_logs",
    indices = [Index(value = ["timestamp"])]
)
data class AutomationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long? = null,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

class BingwaConverters {
    @TypeConverter
    fun fromOrderStatus(status: OrderStatus): String = status.name

    @TypeConverter
    fun toOrderStatus(value: String): OrderStatus =
        runCatching { OrderStatus.valueOf(value) }.getOrDefault(OrderStatus.FAILED)

    @TypeConverter
    fun fromLogLevel(level: LogLevel): String = level.name

    @TypeConverter
    fun toLogLevel(value: String): LogLevel =
        runCatching { LogLevel.valueOf(value) }.getOrDefault(LogLevel.INFO)

    @TypeConverter
    fun fromExecutionMode(mode: UssdExecutionMode): String = mode.name

    @TypeConverter
    fun toExecutionMode(value: String): UssdExecutionMode =
        runCatching { UssdExecutionMode.valueOf(value) }
            .getOrDefault(UssdExecutionMode.INTERACTIVE_MENU)
}
