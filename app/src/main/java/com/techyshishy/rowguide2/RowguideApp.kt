package com.techyshishy.rowguide2

import android.app.Application
import android.content.Context
import com.techyshishy.rowguide2.data.RowguideServices
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

@HiltAndroidApp
class RowguideApp : Application() {
    @Inject lateinit var services: RowguideServices
}

@Module
@InstallIn(SingletonComponent::class)
object ServicesModule {
    @Provides
    @Singleton
    fun services(@ApplicationContext context: Context): RowguideServices =
        RowguideServices(context, FirebaseSetup.app(context), "rowguide.db")
}
