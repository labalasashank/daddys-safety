package com.daddyssafety.core.data.di

import android.content.Context
import androidx.room.Room
import com.daddyssafety.core.data.local.DaddySafetyDatabase
import com.daddyssafety.core.data.local.FamilyCacheDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): DaddySafetyDatabase =
        Room.databaseBuilder(
            context,
            DaddySafetyDatabase::class.java,
            "daddys_safety.db"
        ).fallbackToDestructiveMigration(dropAllTables = true).build()

    @Provides
    fun provideFamilyCacheDao(db: DaddySafetyDatabase): FamilyCacheDao =
        db.familyCacheDao()
}
