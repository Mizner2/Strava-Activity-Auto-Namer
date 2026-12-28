// app/src/main/java/com/example/stravaautonamer/ui/viewmodel/GpxViewModel.kt
package com.example.stravaautonamer.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.stravaautonamer.StravaAutoNamerApp
import com.example.stravaautonamer.data.repository.GpxLibrary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GpxViewModel(private val library: GpxLibrary) : ViewModel() {
    val rides = library.rides
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    fun import(uris: List<Uri>, onDone: () -> Unit) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val failed = library.import(uris)
            _message.value =
                if (failed.isEmpty()) null else "Could not read: ${failed.joinToString()}"
            onDone()
        }
    }

    fun clear(onDone: () -> Unit) {
        viewModelScope.launch {
            library.clear()
            onDone()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                GpxViewModel((this[APPLICATION_KEY] as StravaAutoNamerApp).gpxLibrary)
            }
        }
    }
}
