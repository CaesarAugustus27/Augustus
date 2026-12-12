package org.octavius.ui.window

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemoryLayout
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType

/** Funkcja obsługująca komunikaty okna: `(hwnd, message, wParam, lParam) -> wynik`. */
internal fun interface WindowProcedure {
    fun handle(hwnd: Long, message: Int, wParam: Long, lParam: Long): Long
}

/**
 * Funkcje `user32.dll`, których potrzebuje [CustomTitleBar], wołane przez `java.lang.foreign`. Uchwyty okien to
 * zwykłe `Long`. Tylko Windows: sam dostęp do obiektu ładuje bibliotekę.
 */
internal object User32 {
    private val linker = Linker.nativeLinker()
    private val library = SymbolLookup.libraryLookup("user32", Arena.global())

    private val setWindowLongPtr = function("SetWindowLongPtrW", JAVA_LONG, JAVA_LONG, JAVA_INT, JAVA_LONG)
    private val callWindowProc =
        function("CallWindowProcW", JAVA_LONG, JAVA_LONG, JAVA_LONG, JAVA_INT, JAVA_LONG, JAVA_LONG)
    private val postMessage = function("PostMessageW", JAVA_INT, JAVA_LONG, JAVA_INT, JAVA_LONG, JAVA_LONG)
    private val setWindowPos = function(
        "SetWindowPos", JAVA_INT, JAVA_LONG, JAVA_LONG, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT
    )
    private val getWindow = function("GetWindow", JAVA_LONG, JAVA_LONG, JAVA_INT)
    private val isZoomed = function("IsZoomed", JAVA_INT, JAVA_LONG)
    private val getDpiForWindow = function("GetDpiForWindow", JAVA_INT, JAVA_LONG)
    private val getSystemMetricsForDpi = function("GetSystemMetricsForDpi", JAVA_INT, JAVA_INT, JAVA_INT)
    private val screenToClient = function("ScreenToClient", JAVA_INT, JAVA_LONG, JAVA_LONG)
    private val trackMouseEvent = function("TrackMouseEvent", JAVA_INT, JAVA_LONG)
    private val getMessagePos = function("GetMessagePos", JAVA_INT)
    private val getKeyState = function("GetKeyState", JAVA_INT, JAVA_INT)
    private val releaseCapture = function("ReleaseCapture", JAVA_INT)

    /**
     * Podmienia procedurę okna na [procedure] i zwraca adres poprzedniej, dla [callWindowProcedure]. System woła
     * [procedure] w wątku okna. Wyjątek, który by z niej wyleciał, zamyka całą JVM.
     */
    fun replaceWindowProcedure(hwnd: Long, procedure: WindowProcedure): Long {
        val handle = MethodHandles.lookup().findVirtual(
            WindowProcedure::class.java,
            "handle",
            MethodType.methodType(Long::class.java, Long::class.java, Int::class.java, Long::class.java, Long::class.java)
        ).bindTo(procedure)
        val descriptor = FunctionDescriptor.of(JAVA_LONG, JAVA_LONG, JAVA_INT, JAVA_LONG, JAVA_LONG)
        // Okno woła ten adres aż do zniszczenia, a kilkaset bajtów na okno nie jest warte pilnowania tej chwili.
        val stub = linker.upcallStub(handle, descriptor, Arena.global())
        return setWindowLongPtr.invoke(hwnd, GWLP_WNDPROC, stub.address()) as Long
    }

    fun callWindowProcedure(procedure: Long, hwnd: Long, message: Int, wParam: Long, lParam: Long): Long =
        callWindowProc.invoke(procedure, hwnd, message, wParam, lParam) as Long

    fun postMessage(hwnd: Long, message: Int, wParam: Long, lParam: Long) {
        postMessage.invoke(hwnd, message, wParam, lParam)
    }

    /** Każe oknu policzyć ramkę od nowa (`WM_NCCALCSIZE`), bez zmiany położenia i rozmiaru. */
    fun recalculateFrame(hwnd: Long) {
        setWindowPos.invoke(
            hwnd, 0L, 0, 0, 0, 0, SWP_NOSIZE or SWP_NOMOVE or SWP_NOZORDER or SWP_NOACTIVATE or SWP_FRAMECHANGED
        )
    }

    /** Pierwsze okno potomne albo 0. */
    fun firstChild(hwnd: Long): Long = getWindow.invoke(hwnd, GW_CHILD) as Long

    fun isMaximized(hwnd: Long): Boolean = isZoomed.invoke(hwnd) as Int != 0

    /** Grubość poziomej krawędzi do zmiany rozmiaru, w pikselach monitora, na którym jest okno. */
    fun resizeBorderHeight(hwnd: Long): Int {
        val dpi = getDpiForWindow.invoke(hwnd) as Int
        return getSystemMetricsForDpi.invoke(SM_CYSIZEFRAME, dpi) as Int +
            getSystemMetricsForDpi.invoke(SM_CXPADDEDBORDER, dpi) as Int
    }

    /** Przelicza punkt ekranu ([x], [y]) na współrzędne wnętrza okna. */
    fun screenToClient(hwnd: Long, x: Int, y: Int): Pair<Int, Int> = Arena.ofConfined().use { arena ->
        val point = arena.allocate(JAVA_INT, 2)
        point.setAtIndex(JAVA_INT, 0, x)
        point.setAtIndex(JAVA_INT, 1, y)
        screenToClient.invoke(hwnd, point.address())
        point.getAtIndex(JAVA_INT, 0) to point.getAtIndex(JAVA_INT, 1)
    }

    /** Zamawia jedno `WM_NCMOUSELEAVE`, gdy kursor zejdzie z ramki okna. */
    fun trackNonClientLeave(hwnd: Long) {
        Arena.ofConfined().use { arena ->
            // TRACKMOUSEEVENT: cbSize, dwFlags, hwndTrack, dwHoverTime (z wyrównaniem do 8 bajtów)
            val event = arena.allocate(24L, 8L)
            event.set(JAVA_INT, 0, 24)
            event.set(JAVA_INT, 4, TME_LEAVE or TME_NONCLIENT)
            event.set(JAVA_LONG, 8, hwnd)
            trackMouseEvent.invoke(event.address())
        }
    }

    /** Położenie kursora na ekranie z chwili wysłania bieżącego komunikatu, spakowane jak w `lParam`. */
    fun messagePosition(): Long = (getMessagePos.invoke() as Int).toLong()

    fun isLeftButtonDown(): Boolean = (getKeyState.invoke(VK_LBUTTON) as Int).toShort() < 0

    fun releaseCapture() {
        releaseCapture.invoke()
    }

    private fun function(name: String, result: MemoryLayout, vararg arguments: MemoryLayout): MethodHandle =
        linker.downcallHandle(
            library.find(name).orElseThrow { UnsatisfiedLinkError("user32: $name") },
            FunctionDescriptor.of(result, *arguments)
        )

    private const val GWLP_WNDPROC = -4
    private const val GW_CHILD = 5
    private const val SM_CYSIZEFRAME = 33
    private const val SM_CXPADDEDBORDER = 92
    private const val SWP_NOSIZE = 0x0001
    private const val SWP_NOMOVE = 0x0002
    private const val SWP_NOZORDER = 0x0004
    private const val SWP_NOACTIVATE = 0x0010
    private const val SWP_FRAMECHANGED = 0x0020
    private const val TME_LEAVE = 0x0002
    private const val TME_NONCLIENT = 0x0010
    private const val VK_LBUTTON = 0x01
}

/** Prostokąt `RECT` pod adresem [address], np. z `lParam` komunikatu `WM_NCCALCSIZE`. */
internal class NativeRect(address: Long) {
    private val memory = MemorySegment.ofAddress(address).reinterpret(16)

    var top: Int
        get() = memory.getAtIndex(JAVA_INT, 1)
        set(value) = memory.setAtIndex(JAVA_INT, 1, value)
}
