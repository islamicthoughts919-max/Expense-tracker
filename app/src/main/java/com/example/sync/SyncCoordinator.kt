package com.example.sync

import com.example.data.db.ExpenseDatabase
import com.example.data.db.SyncLogEntity
import com.example.data.db.SyncStateEntity
import com.example.data.model.InitialImportRange
import com.example.data.model.SourceType
import com.example.data.model.SyncStatus
import com.example.data.model.SyncTrigger
import com.example.data.preferences.AppPreferences
import com.example.data.repository.ExpenseRepository
import com.example.domain.CurrencyFormatter
import kotlinx.coroutines.flow.first
import java.util.UUID

data class SyncSummary(
    val smsStatus: SyncStatus,
    val gmailStatus: SyncStatus,
    val message: String
)

/**
 * Coordinates incremental per-source synchronization with independent checkpoints.
 * Guarantees:
 *  - A checkpoint advances ONLY after the source batch is committed successfully.
 *  - SMS and Gmail succeed or fail independently.
 *  - Uses a 5-minute overlap window on SMS timestamps to catch late-arriving alerts.
 *  - Idempotent retries via stable sourceItemId + weighted DuplicateMatcher.
 */
class SyncCoordinator(
    private val db: ExpenseDatabase,
    private val repository: ExpenseRepository,
    private val smsReader: SmsSourceReader,
    private val preferences: AppPreferences
) {
    private val overlapWindowMs = 5 * 60_000L

    suspend fun reconcileSmsPermissionState(hasPermission: Boolean) {
        val current = db.syncDao().getState(SourceType.SMS.name)
            ?: SyncStateEntity(sourceType = SourceType.SMS.name)
        when {
            hasPermission && !current.isEnabled &&
                (current.lastStatus == SyncStatus.PERMISSION_REQUIRED.name || current.lastError != "Disabled by user") -> {
                db.syncDao().upsertState(
                    current.copy(
                        isEnabled = true,
                        lastStatus = SyncStatus.IDLE.name,
                        lastError = null
                    )
                )
            }
            hasPermission && current.lastStatus == SyncStatus.PERMISSION_REQUIRED.name -> {
                db.syncDao().upsertState(
                    current.copy(
                        lastStatus = SyncStatus.IDLE.name,
                        lastError = null
                    )
                )
            }
            !hasPermission && current.isEnabled -> {
                db.syncDao().upsertState(
                    current.copy(
                        lastStatus = SyncStatus.PERMISSION_REQUIRED.name,
                        lastError = "SMS permission required to scan bank alerts"
                    )
                )
            }
        }
    }

    suspend fun setSourceEnabled(sourceType: SourceType, enabled: Boolean) {
        val current = db.syncDao().getState(sourceType.name) ?: SyncStateEntity(sourceType = sourceType.name)
        val status = when {
            sourceType == SourceType.SMS && enabled && !smsReader.hasSmsPermission() -> SyncStatus.PERMISSION_REQUIRED
            sourceType == SourceType.SMS && enabled && current.lastStatus == SyncStatus.PERMISSION_REQUIRED.name -> SyncStatus.IDLE
            sourceType == SourceType.GMAIL && !enabled -> SyncStatus.NOT_CONNECTED
            sourceType == SourceType.GMAIL && enabled -> SyncStatus.NOT_CONNECTED // Requires real OAuth client config
            !enabled -> SyncStatus.IDLE
            else -> runCatching { SyncStatus.valueOf(current.lastStatus) }.getOrDefault(SyncStatus.IDLE)
        }
        val err = when {
            sourceType == SourceType.SMS && enabled && smsReader.hasSmsPermission() -> null
            sourceType == SourceType.SMS && !enabled -> "Disabled by user"
            else -> current.lastError
        }
        db.syncDao().upsertState(current.copy(isEnabled = enabled, lastStatus = status.name, lastError = err))
    }

    suspend fun runSync(trigger: SyncTrigger): SyncSummary {
        val prefs = preferences.preferencesFlow.first()
        val smsState = db.syncDao().getState(SourceType.SMS.name)
            ?: SyncStateEntity(sourceType = SourceType.SMS.name)
        val gmailState = db.syncDao().getState(SourceType.GMAIL.name)
            ?: SyncStateEntity(sourceType = SourceType.GMAIL.name)

        val smsOutcome = syncSms(smsState, trigger, prefs.initialImportRange)
        val gmailOutcome = if (gmailState.isEnabled) {
            recordGmailNotConfigured(gmailState, trigger)
        } else {
            SyncStatus.NOT_CONNECTED
        }

        val msg = buildString {
            append("SMS: ${smsOutcome.first.label}")
            if (smsOutcome.second.isNotBlank()) append(" (${smsOutcome.second})")
            if (gmailState.isEnabled) append(" • Gmail: Setup required")
        }
        return SyncSummary(smsOutcome.first, gmailOutcome, msg)
    }

    private suspend fun syncSms(
        rawCurrent: SyncStateEntity,
        trigger: SyncTrigger,
        initialRange: InitialImportRange
    ): Pair<SyncStatus, String> {
        val hasPerm = smsReader.hasSmsPermission()
        val current = if (
            hasPerm &&
            !rawCurrent.isEnabled &&
            (rawCurrent.lastStatus == SyncStatus.PERMISSION_REQUIRED.name || rawCurrent.lastError != "Disabled by user")
        ) {
            rawCurrent.copy(isEnabled = true, lastStatus = SyncStatus.IDLE.name, lastError = null).also {
                db.syncDao().upsertState(it)
            }
        } else {
            rawCurrent
        }

        if (!current.isEnabled) {
            return SyncStatus.IDLE to "paused"
        }
        val startedAt = System.currentTimeMillis()
        if (!smsReader.hasSmsPermission()) {
            db.syncDao().upsertState(
                current.copy(
                    lastAttemptedSyncAt = startedAt,
                    lastStatus = SyncStatus.PERMISSION_REQUIRED.name,
                    lastError = "SMS permission required to scan bank alerts"
                )
            )
            return SyncStatus.PERMISSION_REQUIRED to "grant permission"
        }

        // Mark syncing without touching lastSuccessfulCheckpoint
        db.syncDao().upsertState(
            current.copy(lastAttemptedSyncAt = startedAt, lastStatus = SyncStatus.SYNCING.name)
        )

        val queryStart = if (current.lastSuccessfulTimestamp > 0L) {
            (current.lastSuccessfulTimestamp - overlapWindowMs).coerceAtLeast(0L)
        } else {
            val days = initialRange.daysBack
            if (days != null) startedAt - days * 86_400_000L else 0L
        }

        val rangeStartLabel = if (queryStart == 0L) "All history" else CurrencyFormatter.formatDayMonth(queryStart)
        val rangeEndLabel = CurrencyFormatter.formatDayMonth(startedAt)

        return try {
            val batch = smsReader.readIncrementalSms(queryStart)
            val result = repository.ingestSmsCandidates(batch.candidates)
            val newBills = repository.upsertDetectedBillAlerts(batch.billAlerts)
            val finishedAt = System.currentTimeMillis()

            // Advance checkpoint ONLY after successful commit!
            val newCheckpointTs = maxOf(current.lastSuccessfulTimestamp, batch.highestTimestampMillis)
            val newCheckpointLabel = if (batch.highestSmsId > 0) {
                "ts:$newCheckpointTs|id:${batch.highestSmsId}"
            } else {
                current.lastSuccessfulCheckpoint ?: "ts:$newCheckpointTs"
            }

            db.syncDao().upsertState(
                current.copy(
                    lastSuccessfulCheckpoint = newCheckpointLabel,
                    lastSuccessfulTimestamp = newCheckpointTs,
                    lastSuccessfulSyncAt = finishedAt,
                    lastAttemptedSyncAt = startedAt,
                    lastStatus = SyncStatus.SUCCESS.name,
                    lastError = null,
                    lastScannedCount = batch.messagesScanned,
                    lastCreatedCount = result.created,
                    lastMatchedCount = result.matched,
                    lastIgnoredCount = result.duplicatesIgnored + result.skippedIgnored,
                    lastReviewCount = result.needsReview
                )
            )

            db.syncDao().insertLog(
                SyncLogEntity(
                    id = "log_${UUID.randomUUID().toString().take(10)}",
                    sourceType = SourceType.SMS.name,
                    triggerType = trigger.name,
                    startedAt = startedAt,
                    finishedAt = finishedAt,
                    rangeStartLabel = rangeStartLabel,
                    rangeEndLabel = rangeEndLabel,
                    itemsScanned = batch.messagesScanned,
                    candidatesFound = batch.candidates.size,
                    transactionsCreated = result.created,
                    transactionsMatched = result.matched,
                    duplicatesIgnored = result.duplicatesIgnored + result.skippedIgnored,
                    needsReviewCount = result.needsReview,
                    status = SyncStatus.SUCCESS.name
                )
            )

            val billsNote = if (newBills > 0) ", $newBills bill alert${if (newBills == 1) "" else "s"}" else ""
            SyncStatus.SUCCESS to "${batch.messagesScanned} scanned, ${result.created} new$billsNote"
        } catch (t: Throwable) {
            val finishedAt = System.currentTimeMillis()
            // Do NOT advance lastSuccessfulCheckpoint or lastSuccessfulSyncAt on failure!
            db.syncDao().upsertState(
                current.copy(
                    lastAttemptedSyncAt = startedAt,
                    lastStatus = SyncStatus.FAILED.name,
                    lastError = t.message ?: "SMS sync failed"
                )
            )
            db.syncDao().insertLog(
                SyncLogEntity(
                    id = "log_${UUID.randomUUID().toString().take(10)}",
                    sourceType = SourceType.SMS.name,
                    triggerType = trigger.name,
                    startedAt = startedAt,
                    finishedAt = finishedAt,
                    rangeStartLabel = rangeStartLabel,
                    rangeEndLabel = rangeEndLabel,
                    status = SyncStatus.FAILED.name,
                    errorSummary = t.message ?: "Unexpected SMS read error"
                )
            )
            SyncStatus.FAILED to (t.message ?: "failed")
        }
    }

    private suspend fun recordGmailNotConfigured(current: SyncStateEntity, trigger: SyncTrigger): SyncStatus {
        val now = System.currentTimeMillis()
        db.syncDao().upsertState(
            current.copy(
                lastAttemptedSyncAt = now,
                lastStatus = SyncStatus.NOT_CONNECTED.name,
                lastError = "Gmail OAuth Client ID required to read Gmail API incrementally"
            )
        )
        db.syncDao().insertLog(
            SyncLogEntity(
                id = "log_${UUID.randomUUID().toString().take(10)}",
                sourceType = SourceType.GMAIL.name,
                triggerType = trigger.name,
                startedAt = now,
                finishedAt = now,
                rangeStartLabel = current.lastSuccessfulCheckpoint ?: "—",
                rangeEndLabel = "—",
                status = SyncStatus.NOT_CONNECTED.name,
                errorSummary = "OAuth connection not configured yet"
            )
        )
        return SyncStatus.NOT_CONNECTED
    }
}
