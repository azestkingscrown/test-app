package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.device.DeviceBridge
import com.example.data.local.AppDatabase
import com.example.data.local.ServerPreferences
import com.example.data.repository.CircleRepository
import com.example.ui.UrimoimApp
import com.example.ui.theme.UrimoimTheme
import com.example.ui.viewmodel.CircleViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getInstance(applicationContext)
        val preferences = ServerPreferences(applicationContext)
        val deviceBridge = DeviceBridge(applicationContext)
        val repository = CircleRepository(
            database = database,
            preferences = preferences,
            deviceBridge = deviceBridge,
        )
        val viewModel = ViewModelProvider(
            this,
            CircleViewModel.Factory(repository),
        )[CircleViewModel::class.java]

        setContent {
            UrimoimTheme {
                UrimoimApp(viewModel = viewModel)
            }
        }
    }
}
