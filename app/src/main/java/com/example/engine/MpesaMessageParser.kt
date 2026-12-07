package com.example.engine

data class ParsedMpesaPayment(
    val mpesaCode: String,
    val amountKes: Int,
    val customerPhone: String,
    val customerName: String,
    val isPhoneMasked: Boolean,
    val rawMessage: String
)

object MpesaMessageParser {

    private val CODE_REGEX = Regex("""\b([A-Z0-9]{10})\b""")
    private val AMOUNT_REGEX = Regex("""(?i)\b(?:Ksh|KES)\.?\s*([\d,]+)(?:\.(\d{1,2}))?""")
    private val PHONE_REGEX = Regex("""(?<!\d)(?:\+?254|0)([71]\d{8})(?!\d)""")
    private val MASKED_PHONE_REGEX = Regex("""(?:\+?254|0)[71]\d{0,3}[*xX]+\d{2,4}""")
    private val NAME_AFTER_FROM_REGEX = Regex(
        """(?i)\bfrom\s+([A-Z][A-Z\s'.-]{1,40}?)(?=\s+(?:\+?254|0)[71]|\s+on\b|\s+Account\b|\.)"""
    )
    private val NAME_AFTER_PHONE_REGEX = Regex(
        """(?i)(?:\+?254|0)[71][\d*xX]{6,9}\s*[-–]?\s*([A-Z][A-Z\s'.-]{1,40}?)(?=\s+on\b|\s+Account\b|\.)"""
    )

    fun isAllowedSender(sender: String?, allowedSendersCsv: String): Boolean {
        if (sender.isNullOrBlank()) return false
        val normalizedSender = sender.trim().uppercase()
        val allowed = allowedSendersCsv.split(",")
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
        if (allowed.isEmpty()) return true
        return allowed.any { token -> normalizedSender.contains(token) }
    }

    fun parseIncomingPayment(rawText: String): ParsedMpesaPayment? {
        val text = rawText.trim().replace(Regex("""\s+"""), " ")
        if (text.isBlank()) return null

        val lower = text.lowercase()
        // Must be an incoming M-Pesa confirmation, never an outgoing transfer or airtime purchase
        val looksLikeConfirmed = lower.contains("confirmed")
        val looksLikeReceived = lower.contains("you have received") || lower.contains("received from")
        val isOutgoing = lower.contains("sent to") ||
            lower.contains("paid to") ||
            lower.contains("you bought") ||
            lower.contains("withdraw") ||
            lower.contains("transferred to")

        if (!looksLikeConfirmed || !looksLikeReceived || isOutgoing) {
            return null
        }

        val codeMatch = CODE_REGEX.find(text) ?: return null
        val mpesaCode = codeMatch.groupValues[1].uppercase()

        val amountMatch = AMOUNT_REGEX.find(text) ?: return null
        val wholeAmountStr = amountMatch.groupValues[1].replace(",", "")
        val amountKes = wholeAmountStr.toIntOrNull() ?: return null
        if (amountKes <= 0) return null

        val phoneMatch = PHONE_REGEX.find(text)
        val normalizedPhone = phoneMatch?.let { "0${it.groupValues[1]}" } ?: ""
        val isMasked = normalizedPhone.isEmpty() && MASKED_PHONE_REGEX.containsMatchIn(text)

        val rawName = NAME_AFTER_FROM_REGEX.find(text)?.groupValues?.get(1)
            ?: NAME_AFTER_PHONE_REGEX.find(text)?.groupValues?.get(1)
            ?: "Customer"
        val cleanName = rawName.trim()
            .replace(Regex("""\s+"""), " ")
            .ifBlank { "Customer" }

        return ParsedMpesaPayment(
            mpesaCode = mpesaCode,
            amountKes = amountKes,
            customerPhone = normalizedPhone,
            customerName = cleanName,
            isPhoneMasked = isMasked,
            rawMessage = rawText
        )
    }

    private val AIRTIME_BALANCE_REGEX = Regex(
        """(?i)(?:airtime\s+balance|current\s+balance|account\s+balance|balance|bal)\s*(?:is|:)?\s*(?:ksh\.?|kes\.?)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    fun parseAirtimeBalanceKes(responseText: String): Double? {
        val text = responseText.trim().replace(Regex("""\s+"""), " ")
        if (text.isBlank()) return null
        val match = AIRTIME_BALANCE_REGEX.find(text) ?: AMOUNT_REGEX.find(text) ?: return null
        return match.groupValues[1].replace(",", "").toDoubleOrNull()
    }

    fun normalizeKenyanPhone(input: String): String? {
        val digits = input.filter { it.isDigit() }
        return when {
            digits.length == 10 && (digits.startsWith("07") || digits.startsWith("01")) -> digits
            digits.length == 12 && digits.startsWith("254") &&
                (digits[3] == '7' || digits[3] == '1') -> "0${digits.substring(3)}"
            digits.length == 9 && (digits.startsWith("7") || digits.startsWith("1")) -> "0$digits"
            else -> null
        }
    }
}
