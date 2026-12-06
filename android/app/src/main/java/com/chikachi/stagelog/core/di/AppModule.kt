package com.chikachi.stagelog.core.di

import android.content.Context
import androidx.room.Room
import com.chikachi.stagelog.core.database.EventDao
import com.chikachi.stagelog.core.database.StageLogDatabase
import com.chikachi.stagelog.core.database.TicketApplicationDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideHttpClient(): HttpClient = HttpClient(OkHttp)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): StageLogDatabase =
        Room.databaseBuilder(
            context,
            StageLogDatabase::class.java,
            "stagelog_jp.db",
        ).fallbackToDestructiveMigration().build()

    @Provides
    fun provideEventDao(database: StageLogDatabase): EventDao = database.eventDao()

    @Provides
    fun provideTicketApplicationDao(database: StageLogDatabase): TicketApplicationDao =
        database.ticketApplicationDao()
}
