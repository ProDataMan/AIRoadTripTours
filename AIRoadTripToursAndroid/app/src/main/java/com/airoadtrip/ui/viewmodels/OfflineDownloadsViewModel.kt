package com.airoadtrip.ui.viewmodels

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.core.models.Tour
import com.airoadtrip.core.utils.Result
import com.airoadtrip.data.manager.OfflineTourDownloadManager
import com.airoadtrip.domain.repository.TourRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for preparing saved tours for offline use.
 *
 * A download caches each POI's narration text (spoken by on-device TTS) and images,
 * so a tour can run with no signal.
 */
@HiltViewModel
class OfflineDownloadsViewModel @Inject constructor(
    private val downloadManager: OfflineTourDownloadManager,
    private val tourRepository: TourRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val activeDownloads: StateFlow<Map<String, OfflineTourDownloadManager.DownloadProgress>> =
        downloadManager.activeDownloads

    private val _tours = MutableStateFlow<List<Tour>>(emptyList())
    val tours: StateFlow<List<Tour>> = _tours.asStateFlow()

    private val _isNetworkAvailable = MutableStateFlow(true)
    val isNetworkAvailable: StateFlow<Boolean> = _isNetworkAvailable.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _isNetworkAvailable.value = checkNetwork()
        viewModelScope.launch {
            _tours.value = (tourRepository.getSavedTours() as? Result.Success)?.data ?: emptyList()
        }
    }

    fun download(tour: Tour) {
        viewModelScope.launch {
            try {
                downloadManager.downloadTourPackage(tour, requireWifi = false)
                _message.value = "${tour.name} is ready offline"
            } catch (e: Exception) {
                _message.value = "Download failed: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    fun cancel(tourId: String) {
        downloadManager.cancelDownload(tourId)
    }

    fun delete(tourId: String) {
        viewModelScope.launch {
            downloadManager.deleteOfflinePackage(tourId)
            _message.value = "Offline package removed"
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    private fun checkNetwork(): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
