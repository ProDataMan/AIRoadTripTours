package com.airoadtrip.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.data.ai.AIServiceDiagnostics
import com.airoadtrip.data.ai.DiagnosticReport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for AI Service Diagnostics screen.
 */
@HiltViewModel
class AIServiceDiagnosticsViewModel @Inject constructor(
    private val diagnostics: AIServiceDiagnostics
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiagnosticsUiState())
    val uiState: StateFlow<DiagnosticsUiState> = _uiState.asStateFlow()

    /**
     * Run comprehensive diagnostics on the AI service.
     */
    fun runDiagnostics() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRunning = true, logs = emptyList()) }

            try {
                val report = diagnostics.runDiagnostics()
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        report = report,
                        logs = listOf("Diagnostics complete - check logcat with tag 'AIServiceDiag' for details")
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        logs = listOf("Error running diagnostics: ${e.message}")
                    )
                }
            }
        }
    }
}

/**
 * UI state for diagnostics screen.
 */
data class DiagnosticsUiState(
    val isRunning: Boolean = false,
    val report: DiagnosticReport? = null,
    val logs: List<String> = emptyList()
)
