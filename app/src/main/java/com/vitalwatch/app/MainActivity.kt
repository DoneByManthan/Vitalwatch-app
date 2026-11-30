package com.vitalwatch.app

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.vitalwatch.app.domain.repository.AuthRepository
import com.vitalwatch.app.presentation.navigation.VitalWatchNavGraph
import com.vitalwatch.app.presentation.theme.VitalWatchTheme
import com.vitalwatch.app.sync.SyncWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        Log.d("VW-MAIN", "1️⃣ onCreate START — before super.onCreate()")
        try {
            super.onCreate(savedInstanceState)
            Log.d("VW-MAIN", "2️⃣ super.onCreate() OK — Hilt field injection done")
        } catch (e: Throwable) {
            Log.e("VW-MAIN", "💥 CRASH in super.onCreate() — Hilt injection failed", e)
            throw e
        }

        Log.d("VW-MAIN", "3️⃣ Scheduling SyncWorker")
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { SyncWorker.schedule(applicationContext) }
                .onFailure { Log.e("VW-MAIN", "SyncWorker schedule failed", it) }
        }

        Log.d("VW-MAIN", "4️⃣ Calling setContent{}")
        try {
            setContent {
                Log.d("VW-MAIN", "5️⃣ Inside setContent — VitalWatchTheme composing")
                VitalWatchTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        Log.d("VW-MAIN", "6️⃣ Inside Surface — collecting isLoggedIn")
                        val navController = rememberNavController()
                        val isLoggedIn by authRepository.isLoggedIn()
                            .collectAsStateWithLifecycle(initialValue = false)

                        Log.d("VW-MAIN", "7️⃣ isLoggedIn=$isLoggedIn — launching NavGraph")
                        VitalWatchNavGraph(
                            navController = navController,
                            isLoggedIn = isLoggedIn
                        )
                    }
                }
            }
            Log.d("VW-MAIN", "8️⃣ setContent{} returned successfully")
        } catch (e: Throwable) {
            Log.e("VW-MAIN", "💥 CRASH in setContent{}", e)
            throw e
        }
    }
}
