package org.octavius.ui.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import org.jetbrains.compose.resources.decodeToSvgPainter

/** Ikona aplikacji dla okien i paska zadań. Ten sam obrazek jest w `desktop-app/app-icon.ico`, dla exe i skrótów. */
@Composable
fun rememberAppIcon(): Painter {
    val density = LocalDensity.current
    return remember(density) {
        CustomTitleBar::class.java.getResourceAsStream("/app-icon.svg")!!
            .use { it.readAllBytes() }
            .decodeToSvgPainter(density)
    }
}
