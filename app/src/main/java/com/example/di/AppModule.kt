package com.example.di

import android.content.Context
import com.example.data.DockRepository
import com.example.data.agent.LocalLlmBridge
import com.example.data.calendar.NativeCalendarReader
import com.example.data.hardware.BatteryTelemetryMonitor
import com.example.data.local.DockDao
import com.example.data.local.DockDatabase
import com.example.data.net.DockHttp
import com.example.data.preferences.DockPreferencesRepository
import com.example.data.weather.WeatherRepository
import com.example.wellness.WellnessRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Singleton

/**
 * App-wide singletons. Broadcast receivers and services that Android starts on its own still
 * call [DockDatabase.getInstance], which returns the same instance provided here.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): DockDatabase = DockDatabase.getInstance(context)

    @Provides
    fun dao(db: DockDatabase): DockDao = db.dockDao()

    @Provides @Singleton
    fun httpClient(@ApplicationContext context: Context): OkHttpClient {
        DockHttp.init(context)
        return DockHttp.client
    }

    @Provides @Singleton
    fun preferences(@ApplicationContext context: Context) = DockPreferencesRepository(context)

    @Provides @Singleton
    fun weather(): WeatherRepository = WeatherRepository()

    @Provides
    fun weatherSource(repo: WeatherRepository): com.example.data.weather.WeatherSource = repo

    @Provides @Singleton
    fun weatherSnapshots(@ApplicationContext context: Context) = com.example.data.weather.WeatherSnapshotStore(context)

    @Provides
    fun networkStatus(@ApplicationContext context: Context) =
        com.example.data.weather.NetworkStatus { DockHttp.isOnline(context) }

    @Provides @Singleton
    fun llmBridge(): LocalLlmBridge = LocalLlmBridge()

    @Provides @Singleton
    fun calendarReader(@ApplicationContext context: Context) = NativeCalendarReader(context)

    @Provides @Singleton
    fun battery(@ApplicationContext context: Context) = BatteryTelemetryMonitor(context)

    @Provides @Singleton
    fun wellness(@ApplicationContext context: Context, dao: DockDao) = WellnessRepository(context, dao)

    @Provides @Singleton
    fun repository(
        dao: DockDao,
        calendar: NativeCalendarReader,
        weather: WeatherRepository,
        llm: LocalLlmBridge
    ) = DockRepository(dockDao = dao, calendarReader = calendar, weatherRepository = weather, localLlmBridge = llm)
}
