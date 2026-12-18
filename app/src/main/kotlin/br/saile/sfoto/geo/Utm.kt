package br.saile.sfoto.geo

import java.util.Locale
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Coordenada geográfica em graus decimais (WGS84 ≈ SIRGAS2000). */
data class LatLon(val lat: Double, val lon: Double) {
    init {
        require(lat in -90.0..90.0) { "latitude fora do intervalo: $lat" }
        require(lon in -180.0..180.0) { "longitude fora do intervalo: $lon" }
    }
}

/** Coordenada UTM. [band] é a letra de latitude (ex.: 'L'). */
data class Utm(val zone: Int, val band: Char, val easting: Double, val northing: Double) {
    /** Ex.: "20L 669378 8736729". */
    fun format(): String = String.format(Locale.ROOT, "%d%c %.0f %.0f", zone, band, easting, northing)
}

/**
 * Projeção UTM no elipsoide WGS84 (SIRGAS2000/GRS80 difere em menos de 1 mm no plano).
 * Séries de Snyder (USGS PP 1395) — erro < 1 mm dentro de ±3° do meridiano central.
 */
object UtmConverter {
    private const val A = 6378137.0
    private const val F = 1 / 298.257223563
    private const val K0 = 0.9996
    private const val FALSE_EASTING = 500_000.0
    private const val FALSE_NORTHING_SOUTH = 10_000_000.0
    private const val BANDS = "CDEFGHJKLMNPQRSTUVWXX"

    private val E2 = F * (2 - F)
    private val EP2 = E2 / (1 - E2)
    private val E4 = E2 * E2
    private val E6 = E4 * E2

    fun zoneOf(lon: Double): Int = (floor((lon + 180) / 6).toInt() + 1).coerceIn(1, 60)

    fun bandOf(lat: Double): Char = BANDS[floor((lat.coerceIn(-80.0, 84.0) + 80) / 8).toInt().coerceIn(0, BANDS.length - 1)]

    private fun centralMeridian(zone: Int) = Math.toRadians((zone - 1) * 6.0 - 180 + 3)

    private fun meridianArc(phi: Double) = A * (
        (1 - E2 / 4 - 3 * E4 / 64 - 5 * E6 / 256) * phi -
            (3 * E2 / 8 + 3 * E4 / 32 + 45 * E6 / 1024) * sin(2 * phi) +
            (15 * E4 / 256 + 45 * E6 / 1024) * sin(4 * phi) -
            (35 * E6 / 3072) * sin(6 * phi)
        )

    fun toUtm(p: LatLon): Utm {
        val zone = zoneOf(p.lon)
        val phi = Math.toRadians(p.lat)
        val n = A / sqrt(1 - E2 * sin(phi).pow(2))
        val t = tan(phi).pow(2)
        val c = EP2 * cos(phi).pow(2)
        val a = cos(phi) * (Math.toRadians(p.lon) - centralMeridian(zone))
        val m = meridianArc(phi)
        val easting = K0 * n * (a + (1 - t + c) * a.pow(3) / 6 + (5 - 18 * t + t * t + 72 * c - 58 * EP2) * a.pow(5) / 120) + FALSE_EASTING
        var northing = K0 * (m + n * tan(phi) * (a * a / 2 + (5 - t + 9 * c + 4 * c * c) * a.pow(4) / 24 +
            (61 - 58 * t + t * t + 600 * c - 330 * EP2) * a.pow(6) / 720))
        if (p.lat < 0) northing += FALSE_NORTHING_SOUTH
        return Utm(zone, bandOf(p.lat), easting, northing)
    }
}
