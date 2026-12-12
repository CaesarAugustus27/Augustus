package org.octavius.ui.window

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.octavius.error.showUnhandledError
import java.awt.event.HierarchyEvent
import java.util.concurrent.ConcurrentHashMap
import javax.swing.SwingUtilities

/** Przycisk okna i kod, pod którym zna go Windows (`WM_NCHITTEST`). */
enum class WindowButton(internal val hitCode: Int) {
    Minimize(8),
    Maximize(9),
    Close(20)
}

/**
 * Okno Windowsa bez systemowego paska tytułu, ale z resztą systemowej ramki: cieniem, zaokrągleniem, zmianą
 * rozmiaru, przyciąganiem do krawędzi i animacjami. `undecorated = true` zabiera je wszystkie.
 *
 * Wnętrze okna sięga górnej krawędzi, więc pasek rysuje aplikacja. Podział pracy:
 * - Przyciski ([WindowButtons]) Compose tylko rysuje, według [hoveredButton] i [pressedButton]. Klikanie obsługuje
 *   okno, bo tylko wtedy Windows pokazuje układy przyciągania nad maksymalizacją. Działają też pod otwartym dialogiem.
 * - Wciśnięcia paska zgłasza Compose ([press]), a przeciąganie i dwuklik obsługuje Windows. Compose wie, co leży na
 *   wierzchu, więc dialog albo menu nachodzące na pasek dalej dostaje swoje kliknięcia.
 *
 * Jedna instancja obsługuje jedno okno, podłączone przez [attach].
 */
class CustomTitleBar {

    /** Przycisk pod kursorem. */
    var hoveredButton by mutableStateOf<WindowButton?>(null)
        private set

    /** Przycisk wciśnięty i jeszcze niepuszczony. */
    var pressedButton by mutableStateOf<WindowButton?>(null)
        private set

    var isMaximized by mutableStateOf(false)
        private set

    // Uchwyty i procedury ustawia wątek UI w takeOver(), a czyta je wątek okna.
    @Volatile private var frame = 0L
    @Volatile private var frameProcedure = 0L
    @Volatile private var canvas = 0L
    @Volatile private var canvasProcedure = 0L

    private val buttonBounds = ConcurrentHashMap<WindowButton, Rect>()

    /** Zabiera oknu pasek tytułu, gdy tylko powstanie jego natywne okno, czyli zanim stanie się widoczne. */
    fun attach(window: ComposeWindow) {
        window.addHierarchyListener { event ->
            if (event.changeFlags and HierarchyEvent.DISPLAYABILITY_CHANGED.toLong() != 0L) {
                // Zdarzenie przychodzi, zanim powstanie natywne okno płótna, które leży w środku.
                SwingUtilities.invokeLater { if (window.isDisplayable) takeOver(window.windowHandle) }
            }
        }
    }

    /** Podaje, gdzie leży [button], we współrzędnych wnętrza okna. */
    internal fun setButtonBounds(button: WindowButton, bounds: Rect) {
        buttonBounds[button] = bounds
    }

    /**
     * Zgłasza wciśnięcie paska lewym przyciskiem. Okno przesuwa się za kursorem aż do puszczenia, a drugie
     * wciśnięcie dwukliku ([isDoubleClick]) maksymalizuje je albo przywraca.
     */
    fun press(isDoubleClick: Boolean) {
        val message = if (isDoubleClick) WM_NCLBUTTONDBLCLK else WM_NCLBUTTONDOWN
        User32.postMessage(frame, TITLE_BAR_PRESS, message.toLong(), 0)
    }

    /** Pokazuje przy kursorze menu systemowe okna, to samo co Alt+Spacja. */
    fun showSystemMenu() = User32.postMessage(frame, SHOW_SYSTEM_MENU, 0, 0)

    private fun takeOver(hwnd: Long) {
        // Płótno, po którym rysuje Compose, to osobne okno natywne zakrywające całe wnętrze.
        val child = User32.firstChild(hwnd)
        frame = hwnd
        canvas = child
        isMaximized = User32.isMaximized(hwnd)
        frameProcedure = User32.replaceWindowProcedure(hwnd, guarded({ frameProcedure }, ::onFrameMessage))
        canvasProcedure = User32.replaceWindowProcedure(child, guarded({ canvasProcedure }, ::onCanvasMessage))
        User32.recalculateFrame(hwnd)
    }

    private fun onFrameMessage(hwnd: Long, message: Int, wParam: Long, lParam: Long): Long {
        fun default() = User32.callWindowProcedure(frameProcedure, hwnd, message, wParam, lParam)

        when (message) {
            WM_NCCALCSIZE -> {
                // Na wejściu prostokąt całego okna, na wyjściu samo wnętrze. Boki i dół zostają takie, jak policzył
                // je system, a góra wraca na krawędź okna.
                val rect = NativeRect(lParam)
                val windowTop = rect.top
                val result = default()
                // Zmaksymalizowane okno wystaje poza ekran o grubość krawędzi.
                rect.top = windowTop + if (User32.isMaximized(hwnd)) User32.resizeBorderHeight(hwnd) else 0
                return result
            }

            WM_NCHITTEST -> {
                val result = default()
                return if (result == HTCLIENT) hitTest(lParam)?.toLong() ?: result else result
            }

            WM_NCMOUSEMOVE -> {
                hoveredButton = buttonAt(wParam)
                User32.trackNonClientLeave(hwnd)
            }

            WM_NCMOUSELEAVE -> {
                hoveredButton = null
                pressedButton = null
            }

            // Domyślna obsługa wciśnięcia narysowałaby na oknie przyciski w stylu Windows 95.
            WM_NCLBUTTONDOWN, WM_NCLBUTTONDBLCLK -> buttonAt(wParam)?.let {
                pressedButton = it
                return 0
            }

            WM_NCLBUTTONUP -> buttonAt(wParam)?.let {
                if (it == pressedButton) click(it)
                pressedButton = null
                return 0
            }

            WM_SIZE -> if (wParam != SIZE_MINIMIZED) isMaximized = wParam == SIZE_MAXIMIZED

            TITLE_BAR_PRESS -> {
                passPressToFrame(hwnd, wParam.toInt())
                return 0
            }

            // WM_NCRBUTTONUP, którym menu otwiera zwykły pasek tytułu, w oknie bez tego paska nic nie robi.
            SHOW_SYSTEM_MENU -> return User32.callWindowProcedure(
                frameProcedure, hwnd, WM_POPUPSYSTEMMENU, 0, User32.messagePosition()
            )
        }
        return default()
    }

    private fun onCanvasMessage(hwnd: Long, message: Int, wParam: Long, lParam: Long): Long {
        // Płótno przepuszcza mysz do ramki tam, gdzie to ona ma ją obsłużyć.
        if (message == WM_NCHITTEST && hitTest(lParam) != null) return HTTRANSPARENT
        return User32.callWindowProcedure(canvasProcedure, hwnd, message, wParam, lParam)
    }

    /** Część ramki pod punktem ekranu spakowanym w [lParam] albo `null`, gdy to zwykłe wnętrze okna. */
    private fun hitTest(lParam: Long): Int? {
        val (x, y) = User32.screenToClient(frame, lParam.toShort().toInt(), (lParam shr 16).toShort().toInt())
        if (!isMaximized && y < User32.resizeBorderHeight(frame)) return HTTOP
        return buttonBounds.entries.find { it.value.contains(Offset(x.toFloat(), y.toFloat())) }?.key?.hitCode
    }

    private fun buttonAt(hitCode: Long): WindowButton? =
        WindowButton.entries.find { it.hitCode.toLong() == hitCode }

    private fun click(button: WindowButton) {
        val command = when (button) {
            WindowButton.Minimize -> SC_MINIMIZE
            WindowButton.Maximize -> if (isMaximized) SC_RESTORE else SC_MAXIMIZE
            WindowButton.Close -> SC_CLOSE
        }
        User32.postMessage(frame, WM_SYSCOMMAND, command, 0)
    }

    /**
     * Oddaje oknu wciśnięcie, które dostało płótno, jakby trafiło w pasek tytułu. [message] to `WM_NCLBUTTONDOWN`
     * albo `WM_NCLBUTTONDBLCLK`. Przy przesuwaniu wraca dopiero po puszczeniu przycisku.
     */
    private fun passPressToFrame(hwnd: Long, message: Int) {
        // Dopóki płótno przechwytuje mysz, system nie przesuwa okna ani go nie maksymalizuje.
        User32.releaseCapture()
        // Puszczonego już przycisku pętla przesuwania by nie zauważyła i okno przykleiłoby się do kursora.
        if (message == WM_NCLBUTTONDBLCLK || User32.isLeftButtonDown()) {
            User32.callWindowProcedure(frameProcedure, hwnd, message, HTCAPTION, User32.messagePosition())
        }
        // Puszczenie mogło już nie trafić do płótna, a Compose dalej na nie czeka.
        User32.postMessage(canvas, WM_LBUTTONUP, 0, 0)
    }

    /** Wyjątek nie może wylecieć do kodu natywnego, więc idzie do siatki, a komunikat do procedury [original]. */
    private fun guarded(original: () -> Long, procedure: WindowProcedure) =
        WindowProcedure { hwnd, message, wParam, lParam ->
            try {
                procedure.handle(hwnd, message, wParam, lParam)
            } catch (e: Throwable) {
                showUnhandledError(e)
                User32.callWindowProcedure(original(), hwnd, message, wParam, lParam)
            }
        }

    private companion object {
        const val WM_SIZE = 0x0005
        const val WM_NCCALCSIZE = 0x0083
        const val WM_NCHITTEST = 0x0084
        const val WM_NCMOUSEMOVE = 0x00A0
        const val WM_NCLBUTTONDOWN = 0x00A1
        const val WM_NCLBUTTONUP = 0x00A2
        const val WM_NCLBUTTONDBLCLK = 0x00A3
        const val WM_SYSCOMMAND = 0x0112
        const val WM_LBUTTONUP = 0x0202
        const val WM_NCMOUSELEAVE = 0x02A2

        // Nieudokumentowany. Tak otwiera menu okna pasek zadań.
        const val WM_POPUPSYSTEMMENU = 0x0313

        // Własne komunikaty, bo przesuwanie i menu muszą ruszyć w wątku okna. Daleko od początku WM_APP, którego
        // używa AWT.
        const val TITLE_BAR_PRESS = 0x8000 + 0x2A00
        const val SHOW_SYSTEM_MENU = TITLE_BAR_PRESS + 1

        const val HTTRANSPARENT = -1L
        const val HTCLIENT = 1L
        const val HTCAPTION = 2L
        const val HTTOP = 12

        const val SIZE_MINIMIZED = 1L
        const val SIZE_MAXIMIZED = 2L

        const val SC_MINIMIZE = 0xF020L
        const val SC_MAXIMIZE = 0xF030L
        const val SC_CLOSE = 0xF060L
        const val SC_RESTORE = 0xF120L
    }
}
