package com.techyshishy.rowguide2

import android.app.Application
import com.techyshishy.rowguide2.data.RowguideServices
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class RowguideApp : Application() {
    val services: RowguideServices get() = TODO()
}
