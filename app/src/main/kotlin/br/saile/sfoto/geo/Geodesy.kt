package br.saile.sfoto.geo

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Medidas no terreno (raio médio da Terra; erro < 0,5% — adequado para campo). */
object Geodesy {
    const val EARTH_RADIUS_M = 6_371_008.8

    fun distance(a: LatLon, b: LatLon): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2).let { it * it } + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).let { it * it }
        return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    fun cardinal(bearing: Double): String {
        val names = arrayOf("N", "NE", "L", "SE", "S", "SO", "O", "NO")
        return names[(((bearing % 360) + 360) % 360 / 45 + 0.5).toInt() % 8]
    }
}
