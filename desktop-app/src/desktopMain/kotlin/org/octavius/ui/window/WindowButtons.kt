package org.octavius.ui.window

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.PointerMatcher
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.onClick
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.octavius.app.localization.AppTr
import org.octavius.localization.Tr

/** Wymiary przycisków okna, takie jak w wysokim pasku tytułu Windows 11. */
object WindowButtonsDefaults {
    private val buttonWidth = 46.dp

    val height: Dp = 48.dp
    val width: Dp = buttonWidth * WindowButton.entries.size

    internal val buttonModifier = Modifier.width(buttonWidth).fillMaxHeight()
}

/** Minimalizacja, maksymalizacja i zamknięcie okna z [titleBar], w kolorach paska na tle `primary`. */
@Composable
fun WindowButtons(titleBar: CustomTitleBar, modifier: Modifier = Modifier) {
    Row(modifier) {
        WindowButton.entries.forEach { button ->
            when (button) {
                WindowButton.Minimize -> WindowButtonView(titleBar, button, Icons.Default.Remove, AppTr.Window.minimize())
                WindowButton.Maximize if titleBar.isMaximized ->
                    WindowButtonView(titleBar, button, Icons.Default.FilterNone, AppTr.Window.restore())
                WindowButton.Maximize ->
                    WindowButtonView(titleBar, button, Icons.Default.CropSquare, AppTr.Window.maximize())
                WindowButton.Close -> WindowButtonView(titleBar, button, Icons.Default.Close, Tr.Action.close())
            }
        }
    }
}

@Composable
private fun WindowButtonView(titleBar: CustomTitleBar, button: WindowButton, icon: ImageVector, description: String) {
    val isHovered = titleBar.hoveredButton == button
    val isPressed = titleBar.pressedButton == button
    val contentColor = MaterialTheme.colorScheme.onPrimary

    val highlight = if (button == WindowButton.Close) CloseRed else contentColor.copy(alpha = 0.15f)
    val background = when {
        isPressed -> highlight.copy(alpha = highlight.alpha * 0.7f)
        isHovered -> highlight
        else -> Color.Transparent
    }

    Box(
        modifier = WindowButtonsDefaults.buttonModifier
            .onGloballyPositioned { titleBar.setButtonBounds(button, it.boundsInWindow()) }
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(16.dp),
            tint = if (button == WindowButton.Close && (isHovered || isPressed)) Color.White else contentColor
        )
    }
}

/**
 * Obszar działający jak pasek tytułu: przeciąganie przesuwa okno, dwuklik je maksymalizuje albo przywraca, a prawy
 * przycisk otwiera menu systemowe. Kliknięcia zużyte przez kontrolki w środku nie liczą się.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.windowTitleBarArea(titleBar: CustomTitleBar): Modifier = this
    .pointerInput(titleBar) {
        awaitEachGesture {
            awaitFirstDown()
            // AWT liczy kliknięcia według ustawień myszy w systemie, a Compose ma na dwuklik stałe 300 ms.
            val clickCount = currentEvent.awtEventOrNull?.clickCount ?: 1
            titleBar.press(isDoubleClick = clickCount % 2 == 0)
        }
    }
    .onClick(matcher = PointerMatcher.mouse(PointerButton.Secondary)) { titleBar.showSystemMenu() }

/** Czerwień zamykania z Windows 11, ta sama w jasnym i ciemnym motywie. */
private val CloseRed = Color(0xFFC42B1C)
