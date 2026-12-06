package com.evacqr.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.evacqr.android.feature.qrresult.EvacqrTheme
import com.evacqr.android.feature.qrresult.LinkViewModel
import com.evacqr.android.feature.qrresult.RootScreen

/**
 * Точка входа. Ссылку приносит система (Verified App Link), встроенного сканера нет.
 *  - холодный запуск: ссылка в [getIntent], обрабатывается в onCreate;
 *  - приложение уже открыто: launchMode=singleTop, ссылка приходит в [onNewIntent];
 *  - поворот экрана: savedInstanceState != null, ссылку повторно не разбираем, состояние хранит ViewModel.
 */
class MainActivity : ComponentActivity() {
    private val viewModel: LinkViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        setContent { EvacqrTheme { RootScreen(viewModel) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        // Запуск с иконки (ACTION_MAIN) данных не несёт: остаёмся на экране ожидания.
        if (intent?.action == Intent.ACTION_VIEW) viewModel.onLink(intent.dataString)
    }
}
