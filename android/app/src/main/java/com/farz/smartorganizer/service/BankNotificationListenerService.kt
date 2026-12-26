package com.farz.smartorganizer.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.farz.smartorganizer.data.local.dao.BankingDao
import com.farz.smartorganizer.data.local.entity.BankingNotificationEntity
import com.farz.smartorganizer.data.local.entity.TransactionRecordEntity
import com.farz.smartorganizer.data.preferences.PreferencesRepository
import com.farz.smartorganizer.engine.BankingNotificationParser
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/**
 * Monitors explicitly enabled banking apps via Android NotificationListenerService.
 * Strictly blocks OTPs/PINs/passwords and stores extracted records locally only.
 */
@AndroidEntryPoint
class BankNotificationListenerService : NotificationListenerService() {

    @Inject lateinit var bankingDao: BankingDao
    @Inject lateinit var preferencesRepository: PreferencesRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.isOngoing) return
        val pkg = sbn.packageName ?: return
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: return

        if (text.isBlank()) return

        serviceScope.launch {
            val enabledApps = bankingDao.getEnabledBankApps()
            val isMonitoredPackage = enabledApps.any { it.packageName == pkg }
            if (!isMonitoredPackage) return@launch

            val prefs = preferencesRepository.settingsFlow.first()
            val parsed = BankingNotificationParser.parse(
                rawText = "$title $text".trim(),
                packageName = pkg,
                bankApps = enabledApps,
                blockSensitive = prefs.blockOtpStorage
            )
            if (parsed.blockedSensitive) return@launch

            val notificationId = UUID.randomUUID().toString()
            val notificationEntity = BankingNotificationEntity(
                id = notificationId,
                dedupKey = parsed.dedupKey,
                packageName = pkg,
                bankName = parsed.bankName,
                originalTitle = title,
                originalText = text,
                languageCode = parsed.languageCode,
                postedAt = sbn.postTime
            )
            val txEntity = TransactionRecordEntity(
                id = UUID.randomUUID().toString(),
                notificationId = notificationId,
                bankName = parsed.bankName,
                transactionType = parsed.transactionType,
                amount = parsed.amount,
                currency = parsed.currency,
                transactionDate = parsed.date,
                transactionTime = parsed.time,
                sender = parsed.sender,
                recipient = parsed.recipient,
                accountRef = parsed.accountRef,
                referenceNumber = parsed.referenceNumber,
                confidence = parsed.confidence,
                needsReview = parsed.needsReview,
                missingFieldsCsv = parsed.missingFields.joinToString(",")
            )
            bankingDao.insertNotificationWithTransaction(notificationEntity, txEntity)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
