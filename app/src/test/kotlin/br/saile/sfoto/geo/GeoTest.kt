package br.saile.sfoto.geo

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoTest {

    @Test
    fun `central meridian on the equator maps to false easting`() {
        val u = UtmConverter.toUtm(LatLon(0.0, -63.0))
        assertEquals(20, u.zone)
        assertEquals(500_000.0, u.easting, 1e-3)
        assertEquals(0.0, u.northing, 1e-3)
    }

    @Test
    fun `northing on central meridian equals scaled meridian arc`() {
        // Arco de meridiano WGS84 a 40° = 4 429 529,03 m (GeographicLib); ×0,9996
        val u = UtmConverter.toUtm(LatLon(40.0, -105.0))
        assertEquals(13, u.zone)
        assertEquals(4_427_757.22, u.northing, 0.05)
    }

    @Test
    fun `known field point in Cacoal - RO`() {
        val u = UtmConverter.toUtm(LatLon(-11.423588, -61.447459))
        assertEquals("20L", "${u.zone}${u.band}")
        assertEquals(669_378.0, u.easting, 1.0)
        assertEquals(8_736_729.0, u.northing, 1.0)
    }

    @Test
    fun `distance and cardinal`() {
        val a = LatLon(-11.0, -61.0)
        val b = LatLon(-11.0, -61.01)
        assertEquals(1091.0, Geodesy.distance(a, b), 2.0)
        assertEquals("O", Geodesy.cardinal(270.0))
    }

    @Test
    fun `utm text on the stamp`() {
        assertEquals("20L 669378 8736729", UtmConverter.toUtm(LatLon(-11.423588, -61.447459)).format())
    }
}
