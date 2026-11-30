package rs.majstor.parkiranje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.majstor.parkiranje.data.City
import rs.majstor.parkiranje.data.Zone
import rs.majstor.parkiranje.data.ZoneGeometry
import rs.majstor.parkiranje.data.ZoneMaps

class ZoneGeometryTest {
    private fun sq(x0: Double, y0: Double, x1: Double, y1: Double) =
        listOf(doubleArrayOf(x0, y0), doubleArrayOf(x1, y0), doubleArrayOf(x1, y1), doubleArrayOf(x0, y1), doubleArrayOf(x0, y0))

    @Test fun pointInsideAndOutside() {
        val poly = listOf(sq(20.0, 44.0, 21.0, 45.0))
        assertTrue(ZoneGeometry.inPolygon(44.5, 20.5, poly))
        assertFalse(ZoneGeometry.inPolygon(45.5, 20.5, poly))
    }

    @Test fun holeIsExcluded() {
        val poly = listOf(sq(20.0, 44.0, 21.0, 45.0), sq(20.4, 44.4, 20.6, 44.6))
        assertFalse(ZoneGeometry.inPolygon(44.5, 20.5, poly))
        assertTrue(ZoneGeometry.inPolygon(44.1, 20.1, poly))
    }

    @Test fun parsesGeoJsonAndMatchesZoneBySms() {
        val city = City(
            "t", "Test", 44.5, 20.5,
            listOf(Zone("t-1", "Crvena", "9111", 60), Zone("t-2", "Žuta", "9112", 60)),
        )
        val geo = """{"type":"FeatureCollection","features":[
          {"type":"Feature","properties":{"sms":"9112","accuracy":"official"},
           "geometry":{"type":"MultiPolygon","coordinates":[[[[20,44],[21,44],[21,45],[20,45],[20,44]]]]}},
          {"type":"Feature","properties":{"sms":"0000"},"geometry":{"type":"Polygon","coordinates":[[[20,44],[21,44],[21,45],[20,44]]]}}
        ]}"""
        val shapes = ZoneMaps.parse(geo, city)
        assertEquals(1, shapes.size)
        assertEquals("t-2", shapes[0].zone.id)
        assertTrue(shapes[0].isOfficial)
        assertTrue(shapes[0].contains(44.5, 20.5))
    }

    @Test fun nearestZoneWithinFiftyMeters() {
        val city = City("t", "Test", 44.5, 20.5, listOf(Zone("t-1", "Crvena", "9111", 60)))
        // Pojas širine ~0.0004° (≈ 32 m) oko lng 20.5.
        val geo = """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"sms":"9111"},
          "geometry":{"type":"Polygon","coordinates":[[[20.4998,44.4],[20.5002,44.4],[20.5002,44.6],[20.4998,44.6],[20.4998,44.4]]]}}]}"""
        val shapes = ZoneMaps.parse(geo, city)
        assertTrue(ZoneMaps.match(shapes, city, 44.5, 20.5)!!.inside)
        val near = ZoneMaps.match(shapes, city, 44.5, 20.5006)   // ≈ 32 m istočno od ivice
        assertTrue(near != null && !near.inside && near.distanceM in 25.0..40.0)
        assertEquals(null, ZoneMaps.match(shapes, city, 44.5, 20.502))  // ≈ 143 m
    }
}
