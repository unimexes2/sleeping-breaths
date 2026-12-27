package app.sleepingbreaths

import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

class MainActivity : ComponentActivity() {
    private val model by viewModels<AppModel>()

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.inChosenLanguage())

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handLanguageToAndroid()
        // The window follows the phone, so it has to be told when only the app is in Arabic, or only the phone.
        if (Build.VERSION.SDK_INT < 33) window.decorView.layoutDirection = resources.configuration.layoutDirection
        if (model.night) window.setBackgroundDrawable(Night.sky.toArgb().toDrawable())
        setContent { App(model) }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) model.interruptCount()
    }
}

@Composable
fun App(model: AppModel) = AppTheme(model.night) {
    StatusBarColours(dark = model.night || isSystemInDarkTheme())
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val message = model.message
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        val text = if (message.plural != 0) resources.getQuantityString(message.plural, message.count, message.count) else resources.getString(message.text)
        val answer = snackbar.showSnackbar(text, message.undo?.let { resources.getString(R.string.undo) }, duration = SnackbarDuration.Long)
        if (answer == SnackbarResult.ActionPerformed) message.undo?.invoke()
        if (model.message === message) model.message = null
    }
    BackHandler(enabled = model.screen != Screen.Home) { model.back() }

    var visits by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { visits++; onPauseOrDispose {} }
    val now = remember(visits, model.screen, model.readings) { System.currentTimeMillis() }

    CompositionLocalProvider(LocalNow provides now) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Box {
        when (val screen = model.screen) {
            Screen.Home -> if (model.pet == null) WelcomeScreen(model) else HomeScreen(model)
            Screen.Count -> CountScreen(model)
            Screen.More -> MoreScreen(model)
            is Screen.EditPet -> PetScreen(model, screen.pet)
            is Screen.EditReading -> ReadingScreen(model, screen.reading)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 80.dp))
    } } }
}

/** Light icons on a dark screen, dark icons on a light one. */
@Composable
private fun StatusBarColours(dark: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    DisposableEffect(window, dark) {
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = !dark
        bars.isAppearanceLightNavigationBars = !dark
        onDispose {}
    }
}
