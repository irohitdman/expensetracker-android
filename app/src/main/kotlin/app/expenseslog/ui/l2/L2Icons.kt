package app.expenseslog.ui.l2

import androidx.compose.ui.graphics.vector.ImageVector
import app.expenseslog.ui.kit.lucide

/** Icons drawn on the L2 canvas (generator kit.py paths, 24 grid, 1.9 stroke). */
object L2I {
    private fun i(name: String, d: String) = lucide(name, d, stroke = 1.9f)
    val back by lazy { i("back", "m15 6-6 6 6 6") }
    val close by lazy { i("close", "M6 6l12 12M18 6 6 18") }
    val alert by lazy { i("alert", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 8v4M12 16h.01") }
    val chevDown by lazy { i("chevd", "m6 9 6 6 6-6") }
    val chev by lazy { i("chev", "m9 6 6 6-6 6") }
    val lock by lazy { i("lock", "M6 11h12v9H6zM8 11V8a4 4 0 0 1 8 0v3") }
    val shield by lazy { i("shield", "M12 3 5 6v6c0 4 3 7.5 7 9 4-1.5 7-5 7-9V6z") }
    val noAccount by lazy { i("noacct", "M15 19a6 6 0 0 0-12 0M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8M17 8l4 4M21 8l-4 4") }
    val server by lazy { i("server", "M4 4h16v6H4zM4 14h16v6H4zM8 7h.01M8 17h.01") }
    val cloud by lazy { i("cloud", "M7 18a5 5 0 0 1-.9-9.9A6 6 0 0 1 18 9a4.5 4.5 0 0 1-.5 9z") }
    val msg by lazy { i("msg", "M4 5h16v11H8l-4 4z") }
    val eyeOff by lazy { i("eyeoff", "M3 3l18 18M10.6 6.1A9.6 9.6 0 0 1 12 6c5 0 9 6 9 6a15.6 15.6 0 0 1-3 3.4M6.6 6.6C4.3 8.1 3 12 3 12s4 6 9 6a8.6 8.6 0 0 0 4.4-1.2M9.9 9.9a3 3 0 0 0 4.2 4.2") }
    val phone by lazy { i("phone", "M8 3h8a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM11 18h2") }
    val bell by lazy { i("bell", "M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15zM10 20h4") }
    val search by lazy { i("search", "M11 4.5a6.5 6.5 0 1 0 0 13 6.5 6.5 0 0 0 0-13M20 20l-4-4") }
    val plus by lazy { i("plus", "M5 12h14M12 5v14") }
    val check by lazy { i("check", "m5 12.5 4.5 4.5L19 7.5") }
    val swipe by lazy { i("swipe", "M19 12H5m6-6-6 6 6 6") }
    val sliders by lazy { i("sliders", "M4 7h10M18 7h2M4 17h4M12 17h8M14 5v4M8 15v4") }
    val clock by lazy { i("clock", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M12 7v5l3 2") }
    val down by lazy { i("down", "M12 4v14M6 12l6 6 6-6") }
    val arrowDown by lazy { i("arrowdown", "M12 5v14M6 13l6 6 6-6") }
    val grid by lazy { i("grid", "M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z") }
    val key by lazy { i("key", "M15 3a6 6 0 0 0-5.7 7.9L3 17.2V21h3.8v-2h2v-2h2l1.3-1.3A6 6 0 1 0 15 3zM16.5 7.5h.01") }
    val swap by lazy { i("repeat", "M17 2l4 4-4 4M3 11V9a3 3 0 0 1 3-3h15M7 22l-4-4 4-4M21 13v2a3 3 0 0 1-3 3H3") }
    val drive by lazy { i("drive", "M8 3h8l6 11-4 7H6l-4-7zM8 3l6 11M2 14h12M16 3 10 14") }
    val finger by lazy { i("finger", "M12 11v3a8 8 0 0 1-1 4M8.5 8.5A5 5 0 0 1 17 12v1.5M7 12a5 5 0 0 1 .3-1.7M6.2 16.5A12 12 0 0 0 7 13M14.5 15.5a14 14 0 0 1-.8 4.3M17 17a18 18 0 0 0 .3-2M4.5 9A9 9 0 0 1 20 9.5") }
    val cal by lazy { i("cal", "M4 6h16v14H4zM4 10h16M8 3v4M16 3v4") }
    val cash by lazy { i("cash", "M2 9a2 2 0 0 1 2-2h13a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2zM6 4h13a3 3 0 0 1 3 3v7M10.5 10.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5") }
    val wallet by lazy { i("wallet", "M19 7V5a1 1 0 0 0-1-1H5a2 2 0 0 0 0 4h15a1 1 0 0 1 1 1v4h-3a2 2 0 0 0 0 4h3a1 1 0 0 0 1-1v-2M3 6v12a2 2 0 0 0 2 2h15a1 1 0 0 0 1-1v-3") }
    val titleT by lazy { i("title", "M5 6V5h14v1M12 5v14M9 19h6") }
    val note by lazy { i("note", "M5 4h14v16H5zM9 9h6M9 13h6M9 17h3") }
    val user by lazy { i("user", "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8M5 20a7 7 0 0 1 14 0") }
    // Navigation pill (manual set-up demo)
    val navHome by lazy { i("home", "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8M3 10a2 2 0 0 1 .709-1.528l7-5.999a2 2 0 0 1 2.582 0l7 5.999A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z") }
    val navSpending by lazy { i("spending", "M6 20V10M12 20V4M18 20v-7") }
    val navBudgets by lazy { i("budgets", "M21 12c.552 0 1.005-.449.95-.998a10 10 0 0 0-8.953-8.951c-.55-.055-.998.398-.998.95v8a1 1 0 0 0 1 1zM21.21 15.89A10 10 0 1 1 8 2.83") }
    val navSettings by lazy { i("settings", "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6") }
    // Category glyphs from the canvas
    val catFood by lazy { i("food", "M4 3v7a3 3 0 0 0 6 0V3M7 3v18M17 3c-2 2-3 5-3 8h4V3zM18 11v10") }
    val catTransport by lazy { i("transport", "M5 17h14v-5l-2-5H7l-2 5zM5 12h14M7 17v2M17 17v2") }
}
