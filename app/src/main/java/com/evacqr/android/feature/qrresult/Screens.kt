package com.evacqr.android.feature.qrresult

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evacqr.android.R
import com.evacqr.android.feature.navigation.EvacuationScreen
import com.evacqr.domain.usecase.Advice

/** Высококонтрастная тема без динамических цветов: читаемость важнее оформления. */
@Composable
fun EvacqrTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF00522B), onPrimary = Color.White,
            background = Color.White, onBackground = Color.Black,
            surface = Color.White, onSurface = Color.Black,
            error = Color(0xFFB00020),
        ),
        content = content,
    )
}

@Composable
fun RootScreen(vm: LinkViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()) {
        when (val s = state) {
            UiState.Waiting -> MessageScreen(stringResource(R.string.waiting_title), stringResource(R.string.waiting_body), isError = false)
            is UiState.Error -> MessageScreen(
                stringResource(R.string.error_title),
                stringResource(
                    when (s.advice) {
                        Advice.RESCAN -> R.string.error_rescan
                        Advice.UPDATE_APP -> R.string.error_update
                        Advice.CONTACT_ADMIN -> R.string.error_admin
                    },
                ),
                isError = true,
            )
            is UiState.Ready -> EvacuationScreen(s.pkg)
        }
    }
}

@Composable
private fun MessageScreen(title: String, body: String, isError: Boolean) {
    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            title, fontSize = 28.sp, lineHeight = 34.sp,
            color = if (isError) MaterialTheme.colorScheme.error else Color.Black,
        )
        Spacer(Modifier.height(16.dp))
        Text(body, fontSize = 20.sp, lineHeight = 28.sp, color = Color.Black)
    }
}
