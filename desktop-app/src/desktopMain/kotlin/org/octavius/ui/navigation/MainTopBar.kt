package org.octavius.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import org.octavius.app.localization.AppTr
import org.octavius.localization.Tr
import org.octavius.ui.window.CustomTitleBar
import org.octavius.ui.window.WindowButtons
import org.octavius.ui.window.WindowButtonsDefaults
import org.octavius.ui.window.windowTitleBarArea

/**
 * Pasek górny okna z tytułem i przyciskami nawigacyjnymi.
 *
 * Wyświetla wyśrodkowany pasek z dynamicznym tytułem oraz opcjonalnymi przyciskami "Wstecz" i ustawień. Jest też
 * paskiem tytułu okna: można za niego przeciągać okno, a po prawej ma przyciski okna.
 *
 * @param title Tekst tytułu wyświetlany w środku paska
 * @param titleBar Pasek tytułu okna, który ten pasek zastępuje
 * @param showBackButton Czy pokazać przycisk "Wstecz" po lewej stronie
 * @param onBackClicked Callback wywoływany po kliknięciu przycisku "Wstecz"
 * @param onSettingsClicked Callback wywoływany po kliknięciu przycisku ustawień; `null` ukrywa przycisk
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainTopAppBar(
    title: String,
    titleBar: CustomTitleBar,
    showBackButton: Boolean = false,
    onBackClicked: () -> Unit = {},
    onSettingsClicked: (() -> Unit)? = null
) {
    Box(Modifier.windowTitleBarArea(titleBar)) {
        CenterAlignedTopAppBar(
            title = {
                // Animujemy treść tytułu, aby przejścia były płynne
                AnimatedContent(targetState = title) { targetTitle ->
                    Text(
                        text = targetTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis // W razie gdyby tytuł był za długi
                    )
                }
            },
            navigationIcon = {
                AnimatedVisibility(visible = showBackButton) {
                    IconButton(onClick = onBackClicked) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = Tr.Navigation.back()
                        )
                    }
                }
            },
            actions = {
                if (onSettingsClicked != null) {
                    IconButton(onClick = onSettingsClicked) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = AppTr.Settings.title()
                        )
                    }
                }
                // Miejsce na przyciski okna, które leżą na wierzchu.
                Spacer(Modifier.width(WindowButtonsDefaults.width))
            },
            expandedHeight = WindowButtonsDefaults.height,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.primary,
                titleContentColor = MaterialTheme.colorScheme.onPrimary,
                navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                actionIconContentColor = MaterialTheme.colorScheme.onPrimary
            )
        )
        WindowButtons(titleBar, Modifier.align(Alignment.TopEnd).height(WindowButtonsDefaults.height))
    }
}
