package com.example.engine

data class ParsedMpesaPayment(
    val mpesaCode: String,
    val amountKes: Int,
    val customerPhone: String,
    val customerName: String,
    val isPhoneMasked: Boolean,
    val rawMessage: String,
    val maskedPhonePattern: String = ""
)

enum class MpesaMessageKind {
    RECEIVED,
    SENT_OR_PAYBILL,
    OTHER
}

data class MpesaMessageMeta(
    val mpesaCode: String = "",
    val amountKes: Int? = null,
    val customerName: String = "",
    val customerPhone: String = "",
    val maskedPhonePattern: String = "",
    val isMasked: Boolean = false,
    val kind: MpesaMessageKind = MpesaMessageKind.OTHER
)

object MpesaMessageParser {

    private val CODE_REGEX = Regex("""\b([A-Z0-9]{10})\b""")
    private val AMOUNT_REGEX = Regex("""(?i)\b(?:Ksh|KES)\.?\s*([\d,]+)(?:\.(\d{1,2}))?""")
    private val ACCOUNT_PHONE_REGEX = Regex(
        """(?i)\bAccount(?:\s+Number|\s+No\.?)?\s*:?\s*((?:\+?254|0)[71]\d{8})\b"""
    )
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

    fun looksLikeMpesaMessage(sender: String?, body: String, allowedSendersCsv: String): Boolean {
        if (isAllowedSender(sender, allowedSendersCsv)) return true
        val text = body.trim()
        val upper = text.uppercase()
        val hasCodeAndConfirmed = CODE_REGEX.containsMatchIn(upper) && upper.contains("CONFIRMED")
        return hasCodeAndConfirmed && (upper.contains("M-PESA") || upper.contains("KSH"))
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

        // Check PayBill Account Number first (e.g. "Account Number 0712345678") if customer provided recipient phone unmasked
        val accountPhone = ACCOUNT_PHONE_REGEX.find(text)?.groupValues?.get(1)
            ?.let { normalizeKenyanPhone(it) }
            .orEmpty()
        val directPhone = PHONE_REGEX.find(text)?.let { "0${it.groupValues[1]}" }.orEmpty()
        val normalizedPhone = accountPhone.ifBlank { directPhone }
        val maskedPattern = MASKED_PHONE_REGEX.find(text)?.value.orEmpty()
        val isMasked = normalizedPhone.isEmpty() && maskedPattern.isNotEmpty()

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
            rawMessage = rawText,
            maskedPhonePattern = maskedPattern
        )
    }

    fun parseMessageMeta(rawText: String): MpesaMessageMeta {
        val parsedIncoming = parseIncomingPayment(rawText)
        if (parsedIncoming != null) {
            return MpesaMessageMeta(
                mpesaCode = parsedIncoming.mpesaCode,
                amountKes = parsedIncoming.amountKes,
                customerName = parsedIncoming.customerName,
                customerPhone = parsedIncoming.customerPhone,
                maskedPhonePattern = parsedIncoming.maskedPhonePattern,
                isMasked = parsedIncoming.isPhoneMasked,
                kind = MpesaMessageKind.RECEIVED
            )
        }

        val text = rawText.trim().replace(Regex("""\s+"""), " ")
        val lower = text.lowercase()
        val code = CODE_REGEX.find(text)?.groupValues?.get(1)?.uppercase().orEmpty()
        val amount = AMOUNT_REGEX.find(text)?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull()
        val masked = MASKED_PHONE_REGEX.find(text)?.value.orEmpty()
        val phone = PHONE_REGEX.find(text)?.let { "0${it.groupValues[1]}" }.orEmpty()
        val isSentOrPaybill = lower.contains("sent to") ||
            lower.contains("paid to") ||
            lower.contains("you bought") ||
            lower.contains("withdraw") ||
            lower.contains("transferred to")

        return MpesaMessageMeta(
            mpesaCode = code,
            amountKes = amount,
            customerName = "",
            customerPhone = phone,
            maskedPhonePattern = masked,
            isMasked = phone.isEmpty() && masked.isNotEmpty(),
            kind = if (isSentOrPaybill) MpesaMessageKind.SENT_OR_PAYBILL else MpesaMessageKind.OTHER
        )
    }

    fun findMaskedPhoneCandidates(
        maskedPattern: String,
        customerName: String,
        knownContacts: List<Pair<String, String>>
    ): List<String> {
        if (maskedPattern.isBlank() || knownContacts.isEmpty()) return emptyList()
        val normalizedMask = normalizeMaskedPattern(maskedPattern) ?: return emptyList()
        val (prefix, suffix) = normalizedMask

        val cleanName = customerName.trim().lowercase()
        val nameTokens = cleanName.split(Regex("""\s+""")).filter { it.length >= 2 }

        val patternMatches = knownContacts
            .mapNotNull { (rawPhone, rawName) ->
                val phone = normalizeKenyanPhone(rawPhone) ?: return@mapNotNull null
                if (phone.startsWith(prefix) && phone.endsWith(suffix)) {
                    phone to rawName.trim().lowercase()
                } else {
                    null
                }
            }
            .distinctBy { it.first }

        if (patternMatches.isEmpty()) return emptyList()

        val nameScored = patternMatches.sortedByDescending { (_, knownName) ->
            when {
                cleanName.isNotBlank() && knownName == cleanName -> 100
                nameTokens.isNotEmpty() && nameTokens.all { knownName.contains(it) } -> 50
                nameTokens.any { knownName.contains(it) } -> 10
                else -> 0
            }
        }
        return nameScored.map { it.first }
    }

    fun matchMaskedPhoneFromHistory(
        maskedPattern: String,
        customerName: String,
        knownContacts: List<Pair<String, String>>
    ): String? {
        val normalizedMask = normalizeMaskedPattern(maskedPattern) ?: return null
        val (prefix, suffix) = normalizedMask
        val cleanName = customerName.trim().lowercase()
        val nameTokens = cleanName.split(Regex("""\s+""")).filter { it.length >= 2 }

        val matches = knownContacts
            .mapNotNull { (rawPhone, rawName) ->
                val phone = normalizeKenyanPhone(rawPhone) ?: return@mapNotNull null
                if (phone.startsWith(prefix) && phone.endsWith(suffix)) {
                    phone to rawName.trim().lowercase()
                } else {
                    null
                }
            }
            .distinctBy { it.first }

        if (matches.isEmpty()) return null
        if (matches.size == 1) {
            val (phone, knownName) = matches.first()
            // Unique prefix+suffix match when name matches or known record had generic/no name conflict
            if (cleanName == "customer" || knownName == "direct sale" || knownName.isBlank() ||
                nameTokens.any { knownName.contains(it) }
            ) {
                return phone
            }
            return null
        }

        val strongNameMatches = matches.filter { (_, knownName) ->
            cleanName.isNotBlank() && nameTokens.isNotEmpty() && nameTokens.all { knownName.contains(it) }
        }
        return if (strongNameMatches.size == 1) strongNameMatches.first().first else null
    }

    private fun normalizeMaskedPattern(maskedPattern: String): Pair<String, String>? {
        val compact = maskedPattern.trim().replace("+", "")
        val split = compact.split(Regex("""[*xX]+"""))
        if (split.size != 2) return null
        val rawPrefix = split[0].filter { it.isDigit() }
        val suffix = split[1].filter { it.isDigit() }
        if (suffix.length < 2) return null

        val prefix = when {
            rawPrefix.startsWith("254") && rawPrefix.length >= 4 -> "0" + rawPrefix.substring(3)
            rawPrefix.startsWith("0") && rawPrefix.length >= 2 -> rawPrefix
            else -> return null
        }
        if (prefix.length + suffix.length > 10) return null
        return prefix to suffix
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
