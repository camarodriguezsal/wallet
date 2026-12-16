package com.camilo.wallet.service

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.camilo.wallet.domain.repository.InstalledAppInfo
import com.camilo.wallet.domain.repository.InstalledAppsProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class InstalledAppsProviderImpl(
    private val context: Context
) : InstalledAppsProvider {

    override suspend fun getInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm: PackageManager = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        val selfPkg = context.packageName

        resolveInfos
            .mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == selfPkg) return@mapNotNull null
                val label = runCatching { ri.loadLabel(pm).toString().trim() }
                    .getOrDefault(pkg)
                    .ifBlank { pkg }
                val lowerCombine = "$pkg ${label.lowercase()}"
                val isFinancial = FINANCIAL_AND_SMS_HINTS.any { lowerCombine.contains(it) }
                InstalledAppInfo(
                    packageName = pkg,
                    displayName = label,
                    isLikelyFinancialOrSms = isFinancial
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.displayName.lowercase() }
    }

    override fun isNotificationListenerEnabled(): Boolean {
        val cn = ComponentName(context, FinancialNotificationListenerService::class.java)
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm != null && runCatching { nm.isNotificationListenerAccessGranted(cn) }.getOrNull() == true) {
            return true
        }
        val enabledPkgs = runCatching {
            NotificationManagerCompat.getEnabledListenerPackages(context)
        }.getOrDefault(emptySet())
        if (context.packageName in enabledPkgs) {
            return true
        }
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        return flat.split(":").any { ComponentName.unflattenFromString(it) == cn }
    }

    companion object {
        private val FINANCIAL_AND_SMS_HINTS = listOf(
            "banco", "bank", "bancolombia", "todo1", "nequi", "nu.production", "nubank",
            "davivienda", "daviplata", "lulo", "bbva", "rappi", "wallet", "gpay",
            "bogota", "occidente", "avvillas", "popular", "colpatria", "scotiabank",
            "itau", "falabella", "dale", "movii", "uala", "littio", "global66", "wise",
            "revolut", "paypal", "binance", "messaging", "mms", "sms", "mensajes", "gmail"
        )
    }
}
