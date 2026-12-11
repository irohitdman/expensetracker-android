package app.expenseslog.data

/**
 * Category colours: the L2 "Bright" palette (Rohit, 30 Nov, 4.15c). Each colour has a tint for its icon
 * square and a darker shade for coloured text. Colours saved by earlier versions (the A2 defaults) are
 * shown as their Bright match, so nothing stored has to change.
 */
object CategoryColors {
    class Bright(val color: Long, val tint: Long, val text: Long)

    private val bright = mapOf(
        "food" to Bright(0xFF09A48F, 0xFFDCF7F0, 0xFF0F8271), "transport" to Bright(0xFF527CF8, 0xFFEAF0FE, 0xFF446CE7),
        "shopping" to Bright(0xFF9F5AC7, 0xFFF6EBFE, 0xFF9954C0), "bills" to Bright(0xFF7D6A4E, 0xFFFCEEDA, 0xFF7D6A4E),
        "fun" to Bright(0xFFDE6389, 0xFFFEEAEF, 0xFFC24A71), "health" to Bright(0xFF885810, 0xFFFEEDDB, 0xFF885810),
        "home" to Bright(0xFF55A54A, 0xFFE6F6E3, 0xFF328327), "personal" to Bright(0xFF1D81A3, 0xFFDDF5FF, 0xFF187EA0),
    )

    /** The 8 colours offered when making a category. */
    val palette = bright.values.map { it.color }

    /** A2 defaults saved before 0.10.0, in the same order as [bright]. */
    private val legacy = listOf(0xFF0E7F7C, 0xFF2F6FD6, 0xFF8A44E6, 0xFF11853F, 0xFFD23A73, 0xFFA35A00, 0xFF6B5B4E, 0xFF2C7A8C)
    private val legacyToBright = legacy.zip(bright.values.toList()).toMap()
    private val byColor = bright.values.associateBy { it.color }

    private val defaults = bright.mapValues { it.value.color } + mapOf("income" to 0xFF14804A, "transfers" to 0xFF5A6271, "uncategorized" to 0xFF5A6271)

    fun forKey(key: String): Long = defaults[key] ?: 0xFF5A6271

    /** The colour to draw for a stored colour. */
    fun display(stored: Long): Long = legacyToBright[stored]?.color ?: stored
    /** Tint for the icon square, when the colour is one of the palette's. */
    fun tint(stored: Long): Long? = (legacyToBright[stored] ?: byColor[stored])?.tint
    /** B3: the split-bar ramp (SHADES "seg" in PWFoodLayoutsL2), main colour first, from the B2 colours. */
    private val seg = mapOf(
        0xFF09A48F to listOf(0xFF09A48F, 0xFF7EC2B3, 0xFFADDAD0, 0xFFD5F0EA), 0xFF9F5AC7 to listOf(0xFF9F5AC7, 0xFFB88FD3, 0xFFCEB2E1, 0xFFE2D1EE),
        0xFF7D6A4E to listOf(0xFF7D6A4E, 0xFF9B8F7D, 0xFFB4AB9F, 0xFFCAC5BD), 0xFF527CF8 to listOf(0xFF527CF8, 0xFF89A9F6, 0xFFB0C7FD, 0xFFD5E2FF),
        0xFFDE6389 to listOf(0xFFDE6389, 0xFFED9DB1, 0xFFFBC3D0, 0xFFFEE8ED), 0xFF885810 to listOf(0xFF885810, 0xFF9F805C, 0xFFB49E85, 0xFFC6B9A9),
        0xFF1D81A3 to listOf(0xFF1D81A3, 0xFF70A2B8, 0xFF9ABCCB, 0xFFBED3DD), 0xFF55A54A to listOf(0xFF55A54A, 0xFF8DC184, 0xFFB5D8AE, 0xFFD9EDD5),
    )
    fun segShades(stored: Long): List<Long>? = seg[display(stored)]

    /** Darker shade for coloured text. */
    fun text(stored: Long): Long = (legacyToBright[stored] ?: byColor[stored])?.text ?: stored
}
