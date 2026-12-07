package com.example.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat

data class InboxSmsRecord(
    val id: Long = 0L,
    val sender: String,
    val body: String,
    val timestampMillis: Long
)

object SmsInboxScanner {

    fun readRecentInboxMessages(
        context: Context,
        withinLastMillis: Long,
        limit: Int = 30
    ): List<InboxSmsRecord> {
        val hasReadSms = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasReadSms) return emptyList()

        val cutoff = System.currentTimeMillis() - withinLastMillis
        val results = mutableListOf<InboxSmsRecord>()

        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val selection = "${Telephony.Sms.DATE} >= ?"
        val selectionArgs = arrayOf(cutoff.toString())
        val sortOrder = "${Telephony.Sms.DATE} DESC"

        runCatching {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(Telephony.Sms._ID)
                val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)

                while (cursor.moveToNext() && results.size < limit) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else results.size.toLong()
                    val sender = if (addrIdx >= 0) cursor.getString(addrIdx).orEmpty() else ""
                    val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                    if (body.isNotBlank()) {
                        results.add(InboxSmsRecord(id, sender, body, date))
                    }
                }
            }
        }
        return results
    }

    fun readMpesaInboxMessages(
        context: Context,
        allowedSendersCsv: String,
        limit: Int = 150,
        scanLimit: Int = 800
    ): List<InboxSmsRecord> {
        val hasReadSms = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasReadSms) return emptyList()

        val results = mutableListOf<InboxSmsRecord>()
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val sortOrder = "${Telephony.Sms.DATE} DESC"

        runCatching {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(Telephony.Sms._ID)
                val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)

                var scanned = 0
                while (cursor.moveToNext() && scanned < scanLimit && results.size < limit) {
                    scanned++
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else scanned.toLong()
                    val sender = if (addrIdx >= 0) cursor.getString(addrIdx).orEmpty() else ""
                    val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                    if (body.isNotBlank() && MpesaMessageParser.looksLikeMpesaMessage(sender, body, allowedSendersCsv)) {
                        results.add(InboxSmsRecord(id, sender, body, date))
                    }
                }
            }
        }
        return results
    }
}
