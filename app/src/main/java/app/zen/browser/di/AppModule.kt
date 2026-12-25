/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.di

import android.content.Context
import androidx.hilt.work.HiltWorkerFactory
import androidx.room.Room
import androidx.work.Configuration
import androidx.work.WorkManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import app.zen.browser.db.ZenDatabase
import app.zen.browser.db.HistoryDao
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.prefs.PreferencesRepositoryImpl

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideZenDatabase(@ApplicationContext context: Context): ZenDatabase {
        return ZenDatabase.getInstance(context)
    }

    @Provides
    @Singleton
    fun provideHistoryDao(database: ZenDatabase): HistoryDao = database.historyDao()

    @Provides
    @Singleton
    fun provideRecentlyClosedDao(database: ZenDatabase): app.zen.browser.db.RecentlyClosedDao = database.recentlyClosedDao()

    @Provides
    @Singleton
    fun provideLoginDao(database: ZenDatabase): app.zen.browser.db.LoginDao = database.loginDao()

    @Provides
    @Singleton
    fun provideWorkManagerConfig(hiltWorkerFactory: HiltWorkerFactory): Configuration {
        return Configuration.Builder()
            .setWorkerFactory(hiltWorkerFactory)
            .build()
    }

    @Provides
    @Singleton
    fun providePreferencesRepository(@ApplicationContext context: Context): PreferencesRepository {
        return PreferencesRepositoryImpl(context)
    }
}
