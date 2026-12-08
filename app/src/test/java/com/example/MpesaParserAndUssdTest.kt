package com.example

import com.example.engine.MpesaMessageParser
import com.example.engine.UssdExecutionResult
import com.example.engine.UssdSessionCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MpesaParserAndUssdTest {

    @Test
    fun parsesStandardMpesaReceivedMessage() {
        val sms = "UB73K9P2L1 Confirmed. You have received Ksh50.00 from JOHN KAMAU 254712345678 on 7/12/26 at 10:15 AM. New M-PESA balance is Ksh1,250.00."
        val parsed = MpesaMessageParser.parseIncomingPayment(sms)

        assertNotNull(parsed)
        assertEquals("UB73K9P2L1", parsed!!.mpesaCode)
        assertEquals(50, parsed.amountKes)
        assertEquals("0712345678", parsed.customerPhone)
        assertEquals("JOHN KAMAU", parsed.customerName)
        assertFalse(parsed.isPhoneMasked)
    }

    @Test
    fun parsesTillReceivedMessageWithCommaAmount() {
        val sms = "UB99A1B2C3 Confirmed. on 7/12/26 at 11:05 AM. Ksh1,500.00 received from 254722987654 MARY WANJIKU. Account Number 12345."
        val parsed = MpesaMessageParser.parseIncomingPayment(sms)

        assertNotNull(parsed)
        assertEquals("UB99A1B2C3", parsed!!.mpesaCode)
        assertEquals(1500, parsed.amountKes)
        assertEquals("0722987654", parsed.customerPhone)
        assertFalse(parsed.isPhoneMasked)
    }

    @Test
    fun detectsMaskedPhoneNumberGracefully() {
        val sms = "UC11D2E3F4 Confirmed. You have received Ksh250.00 from PETER OTIENO 254712***678 on 7/12/26 at 11:10 AM."
        val parsed = MpesaMessageParser.parseIncomingPayment(sms)

        assertNotNull(parsed)
        assertEquals("UC11D2E3F4", parsed!!.mpesaCode)
        assertEquals(250, parsed.amountKes)
        assertEquals("", parsed.customerPhone)
        assertTrue(parsed.isPhoneMasked)
    }

    @Test
    fun ignoresOutgoingMpesaTransactions() {
        val sentSms = "UD22F3G4H5 Confirmed. Ksh50.00 sent to JANE DOE 0712345678 on 7/12/26 at 12:00 PM."
        val boughtAirtime = "UE33H4J5K6 Confirmed. You bought Ksh100.00 of airtime on 7/12/26 at 12:05 PM."

        assertNull(MpesaMessageParser.parseIncomingPayment(sentSms))
        assertNull(MpesaMessageParser.parseIncomingPayment(boughtAirtime))
    }

    @Test
    fun classifiesTransientAndFatalUssdErrors() {
        val transient = UssdSessionCoordinator.classifyCarrierResponse(
            "Connection problem or invalid MMI code."
        )
        assertTrue(transient is UssdExecutionResult.Failure && transient.isTransient)

        val fatal = UssdSessionCoordinator.classifyCarrierResponse(
            "Insufficient balance in your account to complete this transaction."
        )
        assertTrue(fatal is UssdExecutionResult.Failure && !fatal.isTransient)

        val success = UssdSessionCoordinator.classifyCarrierResponse(
            "Dear Customer, you have successfully purchased 1.5GB for 0712345678."
        )
        assertTrue(success is UssdExecutionResult.Success)
    }

    @Test
    fun parsesSafaricomAirtimeBalanceResponses() {
        val msg1 = "Your airtime balance is Ksh 1,245.50. You have 0.00 Okoa Jahazi debt."
        val msg2 = "Current Balance: KES 89.25. Bonus airtime 15.00"
        val msg3 = "Airtime balance is 0.00"

        assertEquals(1245.50, MpesaMessageParser.parseAirtimeBalanceKes(msg1)!!, 0.001)
        assertEquals(89.25, MpesaMessageParser.parseAirtimeBalanceKes(msg2)!!, 0.001)
        assertEquals(0.0, MpesaMessageParser.parseAirtimeBalanceKes(msg3)!!, 0.001)
        assertNull(MpesaMessageParser.parseAirtimeBalanceKes("Invalid MMI code"))
    }

    @Test
    fun includesPatamoreOkoaFriendlyBundlesInCatalog() {
        val patamore = com.example.data.DefaultBundleCatalog.createPatamoreDefaults()
        assertTrue(patamore.isNotEmpty())
        assertTrue(patamore.all { it.category == "Patamore" && it.bundleName.contains("Okoa", ignoreCase = true) })
    }

    @Test
    fun includesSmsBundlesInCatalog() {
        val sms = com.example.data.DefaultBundleCatalog.createSmsDefaults()
        assertTrue(sms.size >= 5)
        assertTrue(
            sms.all {
                it.category == "SMS" &&
                    it.ussdBaseCode == "*188#" &&
                    it.ussdStepSequence.startsWith("8,") &&
                    it.ussdStepSequence.endsWith(",{PHONE},2")
            }
        )
        assertEquals("8,1,1,{PHONE},2", sms.first { it.priceKes == 5 }.ussdStepSequence)
        assertEquals("8,1,2,{PHONE},2", sms.first { it.priceKes == 10 }.ussdStepSequence)
        assertEquals("8,1,3,{PHONE},2", sms.first { it.priceKes == 20 }.ussdStepSequence)
    }

    @Test
    fun parsesPaybillAccountPhoneWhenPayerMasked() {
        val sms = "UD88X1Y2Z3 Confirmed. on 7/12/26 at 1:20 PM. Ksh50.00 received from PETER OTIENO 254712***678. Account Number 0722111222."
        val parsed = MpesaMessageParser.parseIncomingPayment(sms)

        assertNotNull(parsed)
        assertEquals("0722111222", parsed!!.customerPhone)
        assertFalse(parsed.isPhoneMasked)
    }

    @Test
    fun resolvesMaskedPhoneFromCustomerHistory() {
        val known = listOf(
            "0712345678" to "PETER OTIENO",
            "0722987654" to "MARY WANJIKU"
        )
        val matched = MpesaMessageParser.matchMaskedPhoneFromHistory(
            maskedPattern = "254712***678",
            customerName = "PETER OTIENO",
            knownContacts = known
        )
        assertEquals("0712345678", matched)
    }

    @Test
    fun detectsTransientUssdLoadingDialogs() {
        assertTrue(UssdSessionCoordinator.isTransientLoadingDialog("USSD code running..."))
        assertTrue(UssdSessionCoordinator.isTransientLoadingDialog("Please wait..."))
        assertFalse(
            UssdSessionCoordinator.isTransientLoadingDialog(
                "Dear customer, you have successfully purchased 20 Daily SMS for 0712345678."
            )
        )
    }

    @Test
    fun doesNotFalselyClassifyErrorsWithThankYouOrAmbiguousPromptsAsSuccess() {
        val errorWithThankYou = UssdSessionCoordinator.classifyCarrierResponse(
            "Sorry, invalid choice. Thank you for using Safaricom."
        )
        assertTrue(errorWithThankYou is UssdExecutionResult.Failure && !errorWithThankYou.isTransient)

        val ambiguousReply = UssdSessionCoordinator.classifyCarrierResponse(
            "Dear customer, please confirm or reply 1"
        )
        assertNull(ambiguousReply)
    }

    @Test
    fun filtersDialerChromeFromMeaningfulCarrierMessagesAndFormatsStepStages() {
        assertTrue(UssdSessionCoordinator.isNonMeaningfulDialogText("Dialing"))
        assertTrue(UssdSessionCoordinator.isNonMeaningfulDialogText("Calling *188#"))
        assertTrue(UssdSessionCoordinator.isNonMeaningfulDialogText("Safaricom"))
        assertTrue(UssdSessionCoordinator.isNonMeaningfulDialogText("00:04"))
        assertTrue(UssdSessionCoordinator.isNonMeaningfulDialogText("OK"))
        assertFalse(UssdSessionCoordinator.isNonMeaningfulDialogText("1. Buy Daily SMS Bundle\n2. Buy Weekly SMS"))
        assertFalse(UssdSessionCoordinator.isNonMeaningfulDialogText("Connection problem or invalid MMI code."))

        val steps = listOf("8", "1", "1", "0712345678", "2")
        assertTrue(UssdSessionCoordinator.formatStageLabel("*188#", steps, 0).contains("at dial *188#"))
        val midStage = UssdSessionCoordinator.formatStageLabel("*188#", steps, 3)
        assertTrue(midStage.contains("Step 3/5") && midStage.contains("sent '1'") && midStage.contains("Step 4/5 ('0712345678')"))
        val finalStage = UssdSessionCoordinator.formatStageLabel("*188#", steps, 5)
        assertTrue(finalStage.contains("final Step 5/5") && finalStage.contains("sent '2'"))

        UssdSessionCoordinator.startInteractiveSession(
            orderId = 99L,
            baseCode = "*188#",
            steps = steps,
            autoDismissDialog = true
        )
        UssdSessionCoordinator.recordDialogObservation("Calling *188#")
        assertEquals("", UssdSessionCoordinator.activeSession.value?.lastDialogText)
        UssdSessionCoordinator.recordDialogObservation("1. 20 Daily SMS at Ksh 5")
        UssdSessionCoordinator.recordDialogObservation("USSD code running...")
        UssdSessionCoordinator.recordDialogObservation("Safaricom")
        assertEquals("1. 20 Daily SMS at Ksh 5", UssdSessionCoordinator.activeSession.value?.lastDialogText)
        UssdSessionCoordinator.clearSession()
    }
}
