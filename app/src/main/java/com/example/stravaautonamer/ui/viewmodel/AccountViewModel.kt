// app/src/main/java/com/example/stravaautonamer/ui/viewmodel/AccountViewModel.kt
package com.example.stravaautonamer.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.stravaautonamer.StravaAutoNamerApp
import com.example.stravaautonamer.auth.OAuthResult
import com.example.stravaautonamer.auth.StravaOAuth
import com.example.stravaautonamer.data.repository.AccountRepository
import com.example.stravaautonamer.data.repository.RouteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AccountViewModel(
    private val accountRepo: AccountRepository,
    private val routeRepo: RouteRepository,
    private val oauth: StravaOAuth
) : ViewModel() {
    val accounts = accountRepo.accounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val activeAthleteId = accountRepo.activeAthleteId

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    val isOAuthConfigured = oauth.isConfigured

    fun connect(activityContext: Context) = oauth.launch(activityContext)

    fun onRedirect(uri: Uri?) {
        when (val result = oauth.parseRedirect(uri)) {
            is OAuthResult.Success -> attempt { accountRepo.addFromCode(result.code) }
            is OAuthResult.Failure -> _message.value = result.message
            null -> Unit
        }
    }

    fun useDemo() = attempt {
        accountRepo.addDemoAccount()
        routeRepo.seedDemoRoutes()
    }

    fun select(athleteId: Long) = accountRepo.select(athleteId)

    fun remove(athleteId: Long) = attempt { accountRepo.remove(athleteId) }

    private fun attempt(block: suspend () -> Unit) {
        viewModelScope.launch {
            _message.value = null
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = e.userMessage()
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as StravaAutoNamerApp
                AccountViewModel(app.accountRepository, app.routeRepository, app.oauth)
            }
        }
    }
}
