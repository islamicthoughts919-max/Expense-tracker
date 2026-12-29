package com.example.sync

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.example.domain.BillSmsDetector
import com.example.domain.DetectedBillAlert
import com.example.domain.ParsedSmsCandidate
import com.example.domain.SmsParser

data class RawSmsBatch(
    val messagesScanned: Int,
    val candidates: List<ParsedSmsCandidate>,
    val billAlerts: List<DetectedBillAlert> = emptyList(),
    val highestTimestampMillis: Long,
    val highestSmsId: Long
)

class SmsSourceReader(private val context: Context) {

    fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Queries only SMS messages at or after `sinceTimestampMillis` (with a small overlap window
     * supplied by SyncCoordinator to catch late-arriving messages safely).
     */
    fun readIncrementalSms(sinceTimestampMillis: Long): RawSmsBatch {
        if (!hasSmsPermission()) {
            throw SecurityException("READ_SMS permission not granted")
        }

        val candidates = mutableListOf<ParsedSmsCandidate>()
        val billAlerts = mutableListOf<DetectedBillAlert>()
        var scanned = 0
        var maxTs = sinceTimestampMillis
        var maxId = 0L

        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val selection = if (sinceTimestampMillis > 0L) "${Telephony.Sms.DATE} >= ?" else null
        val selectionArgs = if (sinceTimestampMillis > 0L) arrayOf(sinceTimestampMillis.toString()) else null
        val sortOrder = "${Telephony.Sms.DATE} ASC"

        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
            val addrIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)

            while (cursor.moveToNext()) {
                scanned++
                val id = cursor.getLong(idIdx)
                val sender = cursor.getString(addrIdx).orEmpty()
                val body = cursor.getString(bodyIdx).orEmpty()
                val date = cursor.getLong(dateIdx)

                if (date > maxTs) maxTs = date
                if (id > maxId) maxId = id

                val parsed = SmsParser.parse(
                    sourceItemId = "sms_${id}_$date",
                    sender = sender,
                    body = body,
                    timestampMillis = date
                )
                if (parsed != null) {
                    candidates.add(parsed)
                } else {
                    val bill = BillSmsDetector.detect(sender, body, date)
                    if (bill != null) {
                        billAlerts.add(bill)
                    }
                }
            }
        }

        return RawSmsBatch(
            messagesScanned = scanned,
            candidates = candidates,
            billAlerts = billAlerts,
            highestTimestampMillis = maxTs,
            highestSmsId = maxId
        )
    }
}
