package lt.kaunas.meteo.ui

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lt.kaunas.meteo.data.auth.AuthRepository
import lt.kaunas.meteo.data.model.DailyForecastSummary
import lt.kaunas.meteo.data.repository.MeteoRepository

sealed interface AuthUiState {
    data object Checking : AuthUiState
    data class Unauthenticated(
        val isRegisterMode: Boolean = false,
        val isSubmitting: Boolean = false,
        val errorMessage: String? = null
    ) : AuthUiState

    data class Authenticated(
        val uid: String,
        val email: String
    ) : AuthUiState
}

sealed interface WeatherUiState {
    data object Idle : WeatherUiState
    data object Loading : WeatherUiState
    data class Success(
        val placeName: String,
        val latitude: Double,
        val longitude: Double,
        val forecastCreationTimeUtc: String,
        val days: List<DailyForecastSummary>,
        val selectedDateIso: String
    ) : WeatherUiState {
        val selectedDay: DailyForecastSummary?
            get() = days.firstOrNull { it.dateIso == selectedDateIso } ?: days.firstOrNull()
    }

    data class Error(val message: String) : WeatherUiState
}

class MainViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
    private val meteoRepository: MeteoRepository = MeteoRepository()
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthUiState>(AuthUiState.Checking)
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Idle)
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private var lastLoadedUid: String? = null

    init {
        observeAuthChanges()
    }

    private fun observeAuthChanges() {
        viewModelScope.launch {
            authRepository.currentUserFlow.collectLatest { user ->
                if (user == null) {
                    lastLoadedUid = null
                    _weatherState.value = WeatherUiState.Idle
                    val current = _authState.value
                    val keepRegisterMode = (current as? AuthUiState.Unauthenticated)?.isRegisterMode ?: false
                    _authState.value = AuthUiState.Unauthenticated(isRegisterMode = keepRegisterMode)
                } else {
                    _authState.value = AuthUiState.Authenticated(
                        uid = user.uid,
                        email = user.email.orEmpty().ifBlank { "Prisijungęs vartotojas" }
                    )
                    if (lastLoadedUid != user.uid) {
                        lastLoadedUid = user.uid
                        loadKaunasForecast()
                    }
                }
            }
        }
    }

    fun toggleAuthMode() {
        _authState.update { state ->
            if (state is AuthUiState.Unauthenticated && !state.isSubmitting) {
                state.copy(isRegisterMode = !state.isRegisterMode, errorMessage = null)
            } else {
                state
            }
        }
    }

    fun clearAuthError() {
        _authState.update { state ->
            if (state is AuthUiState.Unauthenticated) {
                state.copy(errorMessage = null)
            } else {
                state
            }
        }
    }

    fun submitAuth(email: String, password: String) {
        val current = _authState.value as? AuthUiState.Unauthenticated ?: return
        val trimmedEmail = email.trim()

        if (trimmedEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            _authState.value = current.copy(errorMessage = "Įveskite galiojantį el. pašto adresą.")
            return
        }
        if (password.length < 6) {
            _authState.value = current.copy(errorMessage = "Slaptažodis turi būti bent 6 simbolių ilgio.")
            return
        }

        _authState.value = current.copy(isSubmitting = true, errorMessage = null)

        viewModelScope.launch {
            val result = if (current.isRegisterMode) {
                authRepository.register(trimmedEmail, password)
            } else {
                authRepository.signIn(trimmedEmail, password)
            }

            result.onFailure { error ->
                _authState.update { state ->
                    if (state is AuthUiState.Unauthenticated) {
                        state.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Nepavyko prisijungti."
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun loadKaunasForecast() {
        if (_authState.value !is AuthUiState.Authenticated) {
            _weatherState.value = WeatherUiState.Idle
            return
        }

        _weatherState.value = WeatherUiState.Loading
        viewModelScope.launch {
            meteoRepository.fetchKaunasForecast()
                .onSuccess { data ->
                    val firstDay = data.days.firstOrNull()?.dateIso.orEmpty()
                    _weatherState.value = WeatherUiState.Success(
                        placeName = data.placeName,
                        latitude = data.latitude,
                        longitude = data.longitude,
                        forecastCreationTimeUtc = data.forecastCreationTimeUtc,
                        days = data.days,
                        selectedDateIso = firstDay
                    )
                }
                .onFailure { error ->
                    _weatherState.value = WeatherUiState.Error(
                        message = error.message ?: "Nepavyko gauti Kauno orų prognozės iš meteo.lt."
                    )
                }
        }
    }

    fun selectDay(dateIso: String) {
        _weatherState.update { state ->
            if (state is WeatherUiState.Success) {
                state.copy(selectedDateIso = dateIso)
            } else {
                state
            }
        }
    }

    fun signOut() {
        lastLoadedUid = null
        _weatherState.value = WeatherUiState.Idle
        authRepository.signOut()
    }
}
