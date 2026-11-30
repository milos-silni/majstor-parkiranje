package rs.majstor.parkiranje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import rs.majstor.parkiranje.data.City
import rs.majstor.parkiranje.data.NoZoneReason
import rs.majstor.parkiranje.data.ParkSpot
import rs.majstor.parkiranje.data.Zone
import rs.majstor.parkiranje.data.ZoneMaps
import rs.majstor.parkiranje.data.ZoneSource
import rs.majstor.parkiranje.data.ZoneSuggester

class ZoneSuggesterTest {
    // Ljubičasta je prva (najstroža) — ranije je pogrešno birana kao podrazumevana.
    private val city = City(
        "bg", "Beograd", 44.81, 20.46,
        listOf(Zone("bg-a", "Ljubičasta", "9114", 30), Zone("bg-1", "Crvena", "9111", 60), Zone("bg-2", "Žuta", "9112", 60)),
    )
    // Žuta: pojas oko lng 20.4730 (≈ 32 m širok).
    private val shapes = ZoneMaps.parse(
        """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"sms":"9112","accuracy":"derived-from-streets"},
        "geometry":{"type":"Polygon","coordinates":[[[20.4728,44.80],[20.4732,44.80],[20.4732,44.81],[20.4728,44.81],[20.4728,44.80]]]}}]}""",
        city,
    )

    @Test fun insideZoneSuggestsThatZone() {
        val s = ZoneSuggester.suggest(city, 44.8031, 20.4730, 5f, spots = emptyList(), shapes = shapes, lastZoneId = null)
        assertEquals("bg-2", s.zoneId)
        assertEquals(ZoneSource.MAP_APPROX, s.source)
    }

    @Test fun noMatchNeverDefaultsToFirstZone() {
        val s = ZoneSuggester.suggest(city, 44.8031, 20.4800, 5f, spots = emptyList(), shapes = shapes, lastZoneId = null)  // ≈ 550 m dalje
        assertNull(s.zoneId)
        assertEquals(NoZoneReason.NOT_IN_ZONE, s.noZoneReason)
    }

    @Test fun noMatchFallsBackToLastUsed() {
        val s = ZoneSuggester.suggest(city, 44.8031, 20.4800, 5f, spots = emptyList(), shapes = shapes, lastZoneId = "bg-1")
        assertEquals("bg-1", s.zoneId)
        assertEquals(ZoneSource.LAST_USED, s.source)
    }

    @Test fun impreciseLocationIsNotMatchedToMap() {
        val s = ZoneSuggester.suggest(city, 44.8031, 20.4730, 150f, spots = emptyList(), shapes = shapes, lastZoneId = null)
        assertNull(s.zoneId)
        assertEquals(NoZoneReason.IMPRECISE, s.noZoneReason)
    }

    @Test fun rememberedSpotWinsOverMap() {
        val spot = ParkSpot(44.80312, 20.47302, "bg", "bg-1", 0)
        val s = ZoneSuggester.suggest(city, 44.8031, 20.4730, 5f, spots = listOf(spot), shapes = shapes, lastZoneId = null)
        assertEquals("bg-1", s.zoneId)
        assertEquals(ZoneSource.SPOT, s.source)
    }

    @Test fun spotFromOtherCityOrStaleZoneIsIgnored() {
        val spots = listOf(ParkSpot(44.8031, 20.4730, "ns", "bg-1", 0), ParkSpot(44.8031, 20.4730, "bg", "bg-old", 0))
        assertEquals("bg-2", ZoneSuggester.suggest(city, 44.8031, 20.4730, 5f, spots = spots, shapes = shapes, lastZoneId = null).zoneId)
    }

    @Test fun cityWithoutMapUsesLastUsedOnly() {
        val s = ZoneSuggester.suggest(city, 44.8031, 20.4730, 5f, spots = emptyList(), shapes = emptyList(), lastZoneId = null)
        assertNull(s.zoneId)
        assertEquals(NoZoneReason.NO_MAP, s.noZoneReason)
    }

    @Test fun staleLocationIsNotMatchedToMap() {
        val s = ZoneSuggester.suggest(city, 44.8031, 20.4730, 5f, ageMs = 20_000L, spots = emptyList(), shapes = shapes, lastZoneId = "bg-1")
        assertEquals(NoZoneReason.STALE, s.noZoneReason)
        assertEquals(ZoneSource.LAST_USED, s.source)
    }
}
