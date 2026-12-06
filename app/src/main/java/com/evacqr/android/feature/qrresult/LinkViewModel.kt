package com.evacqr.android.feature.qrresult

import android.util.Log
import androidx.lifecycle.ViewModel
import com.evacqr.android.BuildConfig
import com.evacqr.core.transport.LinkPolicy
import com.evacqr.domain.model.EvacqrPackage
import com.evacqr.domain.usecase.Advice
import com.evacqr.domain.usecase.OpenEvacqrLink
import com.evacqr.domain.usecase.OpenResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface UiState {
    data object Waiting : UiState
    /** Только полностью проверенный пакет. */
    data class Ready(val pkg: EvacqrPackage) : UiState
    data class Error(val advice: Advice) : UiState
}

class LinkViewModel : ViewModel() {
    private val openLink = OpenEvacqrLink(LinkPolicy(BuildConfig.EVAC_HOST, BuildConfig.EVAC_PATH))
    private val _state = MutableStateFlow<UiState>(UiState.Waiting)
    val state: StateFlow<UiState> = _state.asStateFlow()

    /**
     * Новая ссылка всегда заменяет предыдущее состояние. После отказа прежний план не показывается:
     * он относится к другой точке и мог бы ввести в заблуждение.
     */
    fun onLink(url: String?) {
        _state.value = when (val r = openLink(url)) {
            is OpenResult.Success -> UiState.Ready(r.pkg)
            is OpenResult.Failure -> {
                // Подробности только в журнал; в журнал не пишем сами данные ссылки.
                Log.w(TAG, "rejected: category=${r.category} detail=${r.detail}")
                UiState.Error(r.advice)
            }
        }
    }

    private companion object { const val TAG = "EvacQR" }
}
