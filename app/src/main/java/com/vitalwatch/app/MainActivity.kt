package com.vitalwatch.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.lifecycleScope
import com.vitalwatch.app.domain.repository.AuthRepository
import com.vitalwatch.app.presentation.navigation.VitalWatchNavGraph
import com.vitalwatch.app.presentation.theme.VitalWatchTheme
import com.vitalwatch.app.sync.SyncWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        // Install splash screen BEFORE super.onCreate to prevent the black screen flash.
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        var isAuthChecked = false
        // Keep splash screen visible until auth state is known
        splashScreen.setKeepOnScreenCondition { !isAuthChecked }

        // Schedule periodic sync asynchronously off the main thread
        lifecycleScope.launch(Dispatchers.IO) {
            SyncWorker.schedule(applicationContext)
        }

        setContent {
            VitalWatchTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    // collectAsStateWithLifecycle is lifecycle-aware — prevents emissions
                    // when the app is in the background (saves battery, prevents leaks).
                    val isLoggedIn by authRepository.isLoggedIn()
                        .collectAsStateWithLifecycle(initialValue = false)

                    isAuthChecked = true

                    VitalWatchNavGraph(
                        navController = navController,
                        isLoggedIn = isLoggedIn
                    )
                }
            }
        }
    }
}
