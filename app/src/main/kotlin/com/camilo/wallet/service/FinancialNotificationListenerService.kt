package com.camilo.wallet.service

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.camilo.wallet.domain.model.RawNotificationInput
import com.camilo.wallet.domain.usecase.EvaluateScheduledContributionsUseCase
import com.camilo.wallet.domain.usecase.ProcessIncomingNotificationUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class FinancialNotificationListenerService : NotificationListenerService() {

    private val processIncomingNotificationUseCase: ProcessIncomingNotificationUseCase by inject()
    private val evaluateScheduledContributionsUseCase: EvaluateScheduledContributionsUseCase by inject()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.isOngoing) return
        // Ignore our own app's notifications
        if (sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        val body = (if (!bigText.isNullOrBlank()) bigText else normalText).orEmpty()

        if (title.isBlank() && body.isBlank()) return

        val appLabel = runCatching {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault("")

        val postedAt = if (sbn.postTime > 0L) sbn.postTime else System.currentTimeMillis()

        serviceScope.launch {
            runCatching {
                processIncomingNotificationUseCase(
                    input = RawNotificationInput(
                        packageName = sbn.packageName,
                        appDisplayName = appLabel,
                        title = title,
                        body = body,
                        postedAtEpochMillis = postedAt
                    ),
                    bypassAppFilter = false
                )
                evaluateScheduledContributionsUseCase()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
