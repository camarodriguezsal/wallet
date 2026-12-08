package com.camilo.wallet

import android.app.Application
import com.camilo.wallet.di.appModule
import com.camilo.wallet.worker.ScheduledContributionsWorker
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class CustomWalletApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@CustomWalletApp)
            modules(appModule)
        }
        ScheduledContributionsWorker.enqueuePeriodic(this)
    }
}
