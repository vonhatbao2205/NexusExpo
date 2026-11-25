package com.nexus.expo.mapengine

/**
 * Semantic zoom. What is drawn depends on how many screen pixels one metre covers
 * (camera.scale / density = dp per metre):
 *
 * | LOD    | dp/m      | Labels                                                         |
 * |--------|-----------|----------------------------------------------------------------|
 * | OVERVIEW | < 1.7   | district names, landmarks (The Core, stages), level structure   |
 * | DISTRICT | 1.7–4.2 | + booth codes, service icons, stage names                       |
 * | DETAIL   | > 4.2   | + exhibitor names, status chips, next demo / session times      |
 */
enum class Lod {
    OVERVIEW, DISTRICT, DETAIL;

    companion object {
        fun of(scale: Float, density: Float): Lod {
            val dpPerMetre = scale / density
            return when {
                dpPerMetre < 1.7f -> OVERVIEW
                dpPerMetre < 4.2f -> DISTRICT
                else -> DETAIL
            }
        }
    }
}
