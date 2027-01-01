package com.techyshishy.rowguide2

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.techyshishy.rowguide2.ui.AppViewModel
import com.techyshishy.rowguide2.ui.RowguideScreens
import com.techyshishy.rowguide2.ui.RowguideTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A restored activity keeps its screen; a fresh launch reopens the last project.
        if (savedInstanceState == null) model.openLastProject()
        setContent { RowguideTheme { RowguideScreens(model) } }
    }
}
