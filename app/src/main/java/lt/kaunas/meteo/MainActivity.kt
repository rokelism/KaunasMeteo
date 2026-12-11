package lt.kaunas.meteo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lt.kaunas.meteo.ui.AuthUiState
import lt.kaunas.meteo.ui.MainViewModel
import lt.kaunas.meteo.ui.screens.AuthScreen
import lt.kaunas.meteo.ui.screens.WeatherMapScreen
import lt.kaunas.meteo.ui.theme.KaunasMeteoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            KaunasMeteoTheme {
                val mainViewModel: MainViewModel = viewModel()
                val authState by mainViewModel.authState.collectAsStateWithLifecycle()
                val weatherState by mainViewModel.weatherState.collectAsStateWithLifecycle()

                when (val currentAuth = authState) {
                    AuthUiState.Checking -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    is AuthUiState.Unauthenticated -> {
                        AuthScreen(
                            state = currentAuth,
                            onSubmit = mainViewModel::submitAuth,
                            onToggleMode = mainViewModel::toggleAuthMode,
                            onClearError = mainViewModel::clearAuthError
                        )
                    }

                    is AuthUiState.Authenticated -> {
                        WeatherMapScreen(
                            userEmail = currentAuth.email,
                            weatherState = weatherState,
                            onSelectDay = mainViewModel::selectDay,
                            onRetry = mainViewModel::loadKaunasForecast,
                            onSignOut = mainViewModel::signOut
                        )
                    }
                }
            }
        }
    }
}
