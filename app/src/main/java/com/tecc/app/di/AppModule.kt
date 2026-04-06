package com.tecc.app.di

import android.content.Context
import androidx.room.Room
import com.tecc.app.data.local.TeccDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): TeccDatabase = Room.databaseBuilder(
        context,
        TeccDatabase::class.java,
        "tecc_database"
    ).build()
}
