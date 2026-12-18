package com.example.data.preferences

/**
 * Accent themes the dock can use. Earlier builds stored brand-named keys
 * (VALORANT, JETT, KILLJOY, OMEN); [normalize] maps those to the neutral names so saved
 * preferences keep their colour after the rename.
 */
enum class AccentTheme(val key: String, val label: String) {
    CORAL("CORAL", "Coral"),
    SKY("SKY", "Sky"),
    GOLD("GOLD", "Gold"),
    VIOLET("VIOLET", "Violet");

    companion object {
        val DEFAULT = CORAL

        private val legacy = mapOf(
            "VALORANT" to CORAL,
            "JETT" to SKY,
            "KILLJOY" to GOLD,
            "OMEN" to VIOLET
        )

        fun fromKey(raw: String?): AccentTheme {
            val k = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.key == k } ?: legacy[k] ?: DEFAULT
        }

        /** Canonical key for any stored value, legacy or current. */
        fun normalize(raw: String?): String = fromKey(raw).key

        fun isLegacy(raw: String?): Boolean = raw?.trim()?.uppercase() in legacy
    }
}

/** Clock faces. NANO is kept as the stored key for compatibility; it is shown as "Standard". */
enum class ClockFace(val key: String, val label: String) {
    STANDARD("NANO", "Standard"),
    FLIP("FLIP", "Flip"),
    MATRIX("MATRIX", "Matrix"),
    CHRONO("CHRONO", "Chrono");

    companion object {
        fun fromKey(raw: String?): ClockFace =
            entries.firstOrNull { it.key == raw?.trim()?.uppercase() } ?: STANDARD
    }
}
