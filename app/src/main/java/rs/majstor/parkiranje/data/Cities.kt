package rs.majstor.parkiranje.data

/*
 * Brojevi za SMS parking po gradovima (provereno 30.11.2026. na sajtovima javnih preduzeća).
 * verified = false: broj potiče samo iz nezvaničnih/starijih izvora — aplikacija prikazuje upozorenje.
 * Cene su informativne (din/h, sa PDV-om); operater dodatno naplaćuje SMS.
 */

private const val H_STD = "Pon–pet 07–21, sub 07–14"
private const val H_STD15 = "Pon–pet 07–21, sub 07–15"

private class CityBuilder(val id: String) {
    val zones = mutableListOf<Zone>()

    /** Satna zona. */
    fun z(name: String, sms: String, min: Int = 60, max: Int? = null, price: Number? = null, hours: String? = H_STD, note: String? = null) {
        zones += Zone("$id-$sms", name, sms, min, max, price?.toInt(), hours, colorFor(name), note)
    }

    /** Dnevna karta: važi do kraja naplate tog dana. */
    fun day(name: String, sms: String, price: Number? = null, until: Int = 21, untilSat: Int? = 14, note: String? = null) {
        zones += Zone(
            "$id-$sms", name, sms, durationMin = 0, priceRsd = price?.toInt(),
            hours = "Važi do $until h" + (untilSat?.let { ", sub do $it h" } ?: ""),
            color = 0xFF546E7A, note = note, dayUntilHour = until, dayUntilHourSat = untilSat,
        )
    }
}

private fun colorFor(name: String): Long {
    val n = name.lowercase()
    return when {
        "ljubičast" in n -> 0xFF7B1FA2
        "narandžast" in n -> 0xFFF57C00
        "ekstra" in n || "crven" in n || "nult" in n || "zona 0" in n -> 0xFFD32F2F
        "žut" in n -> 0xFFFBC02D
        "zelen" in n -> 0xFF388E3C
        "plav" in n -> 0xFF1976D2
        "bel" in n -> 0xFFB0BEC5
        "ii" in n || "2" in n || "druga" in n -> 0xFFFBC02D
        "iii" in n || "3" in n || "treća" in n -> 0xFF388E3C
        else -> 0xFFD32F2F
    }
}

private fun city(
    id: String, name: String, lat: Double, lng: Double,
    radiusKm: Double = 8.0, verified: Boolean = true, block: CityBuilder.() -> Unit,
): City = City(id, name, lat, lng, CityBuilder(id).apply(block).zones, radiusKm, verified)

object Cities {
    val all: List<City> = listOf(
        city("beograd", "Beograd", 44.8176, 20.4569, radiusKm = 16.0) {
            val h1 = "Pon–sub 07–22, ned 07–14"
            val h2 = "Pon–pet 07–21, sub 07–14"
            z("Ljubičasta zona (A)", "9114", min = 30, max = 30, price = 120, hours = h1, note = "Samo 30 min, bez produženja")
            z("Crvena zona (1)", "9111", max = 60, price = 80, hours = h1, note = "+30 min odgovorom * na potvrdu, u poslednjih 5 min")
            z("Bela zona (B)", "9116", max = 120, price = 65, hours = h1, note = "+60 min odgovorom * na potvrdu")
            z("Žuta zona (2)", "9112", max = 120, price = 65, hours = h2, note = "+60 min odgovorom * na potvrdu")
            z("Zelena zona (3)", "9113", max = 180, price = 55, hours = h2, note = "+60 min odgovorom * na potvrdu")
            z("Plava zona (opšta parkirališta)", "9119", price = 45, hours = "Pon–pet 08–21, sub 08–14")
            day("Dnevna karta – plava zona", "9118", note = "Samo gde je istaknuto na tabli")
        },
        city("novi-sad", "Novi Sad", 45.2551, 19.8452, radiusKm = 10.0) {
            z("Ekstra zona", "8210", max = 60, price = 100)
            z("Crvena zona (I)", "8211", max = 120, price = 60)
            z("Plava zona (II)", "8212", price = 50)
            z("Bela zona (III)", "8218", price = 30)
            day("Dnevna karta (posebna parkirališta)", "8215", price = 95)
        },
        city("nis", "Niš", 43.3209, 21.8958, radiusKm = 10.0) {
            z("Ekstra zona", "9180", max = 60, price = 100)
            z("Crvena zona", "9181", max = 120, price = 70, note = "Drugi sat 210 din")
            z("Zelena zona", "9182", max = 180, price = 55)
            day("Celodnevna karta – crvena zona", "9184", price = 700)
            day("Celodnevna karta – zelena zona", "9185", price = 550)
        },
        city("kragujevac", "Kragujevac", 44.0128, 20.9114) {
            z("Zona 0 (nulta)", "8340", max = 120, price = 70, note = "Drugi sat 140 din")
            z("Zona I", "8341", price = 60)
            z("Zona II", "8342", price = 50)
            day("Dnevna karta – Zona I", "8343", price = 180)
            day("Dnevna karta – Zona II", "8344", price = 150)
        },
        city("subotica", "Subotica", 46.1003, 19.6656) {
            z("Crvena zona (I)", "9241", price = 70)
            z("Žuta zona (II)", "9242", price = 60)
            z("Plava zona (IV)", "9244", price = 45)
            day("Zelena zona (III) – karta 05–15 h", "9243", price = 170, until = 15, untilSat = 15)
            day("Poslovna karta – crvena", "9245", price = 480)
            day("Poslovna karta – žuta", "9246", price = 330)
            day("Poslovna karta – plava", "9247", price = 276)
        },
        city("zrenjanin", "Zrenjanin", 45.3816, 20.3906) {
            z("Crvena zona (I)", "8230", price = 70, hours = H_STD15)
            z("Žuta zona (II)", "8231", price = 60, hours = H_STD15)
            z("Zelena zona (III)", "8232", price = 50, hours = H_STD15)
            day("Dnevna karta – crvena", "8235", price = 490, untilSat = 15)
            day("Dnevna karta – žuta", "8236", price = 420, untilSat = 15)
            day("Dnevna karta – zelena", "8237", price = 350, untilSat = 15)
        },
        city("pancevo", "Pančevo", 44.8708, 20.6403) {
            z("Crvena zona (I)", "9131", max = 120, price = 39)
            z("Žuta zona (II)", "9132", max = 240, price = 33)
            z("Zelena zona (III)", "9134", price = 22)
            day("Dnevna karta – III zona", "9133", price = 88)
        },
        city("cacak", "Čačak", 43.8914, 20.3497) {
            val h = "Pon–pet 07–22, sub 07–15"
            z("Ekstra zona (crvena)", "9320", max = 120, price = 80, hours = h)
            z("Prva zona (žuta)", "9321", price = 60, hours = h)
            z("Druga zona (zelena)", "9322", price = 40, hours = h)
            z("Treća zona (plava)", "9323", price = 30, hours = h)
            day("Dnevna karta (zone 2 i 3)", "9325", until = 22, untilSat = 15)
        },
        city("kraljevo", "Kraljevo", 43.7258, 20.6894, verified = false) {
            z("Zona I", "9361", max = 120, price = 58, hours = null)
            z("Zona II", "9362", price = 41, hours = null)
            day("Dnevna karta (zone II i III)", "9365", price = 235)
        },
        city("krusevac", "Kruševac", 43.5800, 21.3339) {
            z("Crvena / Ekstra zona", "9371", max = 120, price = 60, note = "Drugi sat 100 din")
            z("Žuta zona (I)", "9372", price = 40)
            z("Zelena zona (II)", "9373", max = 180, price = 10, note = "1. sat 10, 2. sat 25, 3. sat 35 din")
            day("Dnevna karta – Zona I", "9370", price = 150, untilSat = 14)
        },
        city("jagodina", "Jagodina", 43.9771, 21.2612) {
            z("Crvena zona (I)", "9501", price = 50, note = "Svaki sledeći sat 84 din")
            z("Žuta zona (II)", "9502", price = 42)
            day("Celodnevna karta – žuta zona", "9504", price = 200)
        },
        city("arandjelovac", "Aranđelovac", 44.3069, 20.5600) {
            z("Crvena zona", "9341", max = 180, price = 50)
            z("Žuta zona", "9342", price = 36)
            z("Zelena zona", "9344", price = 55)
            day("Dnevna karta – žuta", "9343", price = 250)
            day("Dnevna karta – zelena", "9345", price = 250)
        },
        city("paracin", "Paraćin", 43.8600, 21.4078) {
            z("Zona 1 (crvena)", "9351", price = 50, hours = null)
            z("Zona 2 (žuta)", "9352", price = 40, hours = null)
            day("Dnevna karta – Zona 1", "9350", price = 170)
            day("Dnevna karta – Zona 2", "9354", price = 120)
            day("Dnevna karta – Zona 3", "9353", price = 50)
        },
        city("sombor", "Sombor", 45.7733, 19.1122) {
            val h = "Pon–pet 07–20, sub 07–13"
            z("Ekstra zona", "9250", max = 120, price = 65, hours = h)
            z("Zona I (crvena)", "9251", price = 55, hours = h)
            z("Zona II (žuta)", "9252", price = 45, hours = h)
            day("Zona III (dnevna)", "9253", price = 90, until = 15, untilSat = 13)
            day("Celodnevna karta (zone I, II, III)", "9255", price = 255, until = 20, untilSat = 13)
        },
        city("kikinda", "Kikinda", 45.8297, 20.4653) {
            z("Crvena zona (I)", "9231", price = 44.5, hours = H_STD15)
            z("Žuta zona (II)", "9232", price = 33, hours = H_STD15)
            day("Celodnevna karta", "9233", price = 150, untilSat = 15)
            day("Dnevna karta – parking Lidl", "9230", price = 150, untilSat = 15, note = "Prvih 90 min besplatno")
        },
        city("vrsac", "Vršac", 45.1167, 21.3036) {
            z("Prva zona (crvena)", "8131", price = 45)
            z("Druga zona (žuta)", "8132", price = 35)
            day("Dnevna karta (obe zone)", "8133", price = 200)
            day("Dnevna karta – SMS parkiralište (stara zelena pijaca)", "8134", price = 100)
        },
        city("smederevo", "Smederevo", 44.6628, 20.9300) {
            z("Zona I (crvena)", "8661", max = 120, price = 66, note = "Drugi sat 120 din")
            z("Zona II (žuta)", "8662", max = 240, price = 54)
            z("Zona III (zelena)", "8663", price = 42)
            day("Celodnevna karta – Zona III", "8664", price = 204)
        },
        city("pozarevac", "Požarevac", 44.6196, 21.1872) {
            val h = "Pon–pet 08–20, sub 08–14"
            z("Ekstra B zona (narandžasta)", "8124", max = 120, price = 100, hours = h)
            z("B zona (ljubičasta)", "8123", max = 120, price = 60, hours = h)
            z("I zona (crvena)", "8121", max = 180, price = 50, hours = h, note = "2. i 3. sat 80 din")
            z("II zona (žuta)", "8122", price = 30, hours = h)
        },
        city("zajecar", "Zaječar", 43.9036, 22.2847) {
            z("Crvena zona (I)", "9191", price = 63, hours = H_STD15)
            z("Žuta zona (II)", "9192", price = 50, hours = H_STD15)
            day("Dnevna karta – I zona", "9194", price = 320, untilSat = 15)
            day("Dnevna karta – II zona", "9193", price = 152, untilSat = 15)
        },
        city("leskovac", "Leskovac", 42.9981, 21.9461) {
            z("Crvena zona (I)", "8160", price = 33, hours = H_STD15)
            z("Žuta zona (II)", "8161", price = 27, hours = H_STD15)
            day("Celodnevna karta (sve zone)", "8162", price = 150, untilSat = 15)
        },
        city("vranje", "Vranje", 42.5514, 21.9003) {
            z("Ekstra zona (ljubičasta)", "9174", max = 120, price = 50, note = "Drugi sat 90 din")
            z("Crvena zona (1)", "9171", price = 40, note = "Drugi sat 50 din")
            z("Žuta zona (2)", "9172", price = 35)
            day("Celodnevna karta – crvena", "9170", price = 250)
            day("Celodnevna karta – žuta", "9173", price = 150)
        },
        city("pirot", "Pirot", 43.1531, 22.5861) {
            z("Ekstra zona", "9104", max = 120, price = 70)
            z("Prva zona (crvena)", "9101", max = 120, price = 55)
            z("Druga zona (zelena)", "9102", price = 46)
            day("Dnevna karta – crvena", "9100", price = 250)
            day("Dnevna karta – zelena", "9103", price = 220)
        },
        city("zlatibor", "Zlatibor", 43.7290, 19.7000) {
            val h = "Svakog dana 07–21"
            z("Ekstra zona", "8534", price = 120, hours = h)
            z("Crvena zona", "8531", price = 80, hours = h)
            z("Plava zona", "8532", price = 60, hours = h)
            day("Celodnevna karta (plava i crvena)", "8533", price = 600, untilSat = 21)
        },
        city("sabac", "Šabac", 44.7550, 19.6940) {
            z("Crvena zona (I)", "9151", price = 42, hours = null)
            z("Plava zona (II)", "9152", price = 36, hours = null)
            z("Dnevna karta 24 h (zone I i II)", "9150", min = 1440, price = 156, hours = null)
        },
        city("loznica", "Loznica", 44.5340, 19.2240) {
            z("Prva zona (crvena)", "9051", max = 120, price = 54)
            z("Druga zona (plava)", "9052", price = 40)
            day("Dnevna karta – II i III zona", "9050", price = 200)
        },
        city("valjevo", "Valjevo", 44.2740, 19.8900) {
            val h = "Pon–pet 07–20, sub 07–14"
            z("Crvena zona (I)", "9141", max = 120, price = 60, hours = h)
            z("Plava zona (II)", "9142", price = 38, hours = h)
            day("Dnevna karta – plava zona", "9140", price = 168, until = 20)
        },
        city("uzice", "Užice", 43.8590, 19.8490) {
            val h = "Pon–pet 07–20, sub 07–14"
            z("Zona I (crvena)", "8311", max = 120, price = 50, hours = h)
            z("Zona II (plava)", "8312", price = 40, hours = h)
            day("Višesatna karta (samo Zona II)", "8313", price = 150, until = 20)
        },
        city("sremska-mitrovica", "Sremska Mitrovica", 44.9760, 19.6120) {
            z("Zona I (crvena)", "8221", price = 60, hours = "Pon–pet 07–19, sub 07–14")
            z("Zona II (zelena)", "8222", price = 45, hours = "Pon–sub 07–14")
            z("Zona III (žuta)", "8223", price = 45, hours = "Pon–pet 07–15")
            day("Celodnevna – crvena", "8224", price = 300, until = 19)
            day("Celodnevna – zelena", "8225", price = 140, until = 14)
            day("Celodnevna – žuta", "8226", price = 140, until = 15, untilSat = null)
        },
        city("vrnjacka-banja", "Vrnjačka Banja", 43.6237, 20.8935) {
            val h = "Svakog dana 07–21"
            z("Ekstra zona", "9630", max = 120, price = 70, hours = h, note = "Drugi sat 90 din")
            z("1. zona (crvena)", "9631", max = 180, price = 60, hours = h, note = "2. i 3. sat 80 din")
            z("2. zona (zelena)", "9632", price = 60, hours = h, note = "Sledeći sati 80 din")
            day("Dnevna karta – 1. zona", "9633", price = 350, untilSat = 21)
            day("Dnevna karta – 2. zona", "9634", price = 350, untilSat = 21)
        },
        city("kopaonik", "Kopaonik", 43.2850, 20.8120, radiusKm = 6.0) {
            z("Letnja sezona – sat", "9464", price = 100, hours = "Samo leti", note = "Konaci, Hotel Grand, parking Puteva")
            day("Letnja sezona – dnevna karta", "9465", price = 500, untilSat = 21, note = "Samo leti")
        },
        city("raska", "Raška", 43.2862, 20.6136, radiusKm = 5.0) {
            z("Ekstra zona", "9460", max = 120, price = 70)
            z("Zona 1 (crvena)", "9461", price = 50, hours = H_STD15)
            z("Zona 2 (žuta)", "9462", price = 40, hours = H_STD15)
            day("Dnevna karta – Zona 2", "9463", price = 160, untilSat = 15)
        },
        city("stara-pazova", "Stara Pazova", 44.9850, 20.1608, radiusKm = 5.0) {
            z("II zona (crvena)", "8202", price = 40, hours = "Pon–pet 07–15")
            z("I zona (bela)", "8201", price = 50, hours = "Pon–pet 07–15", note = "Broj nije potvrđen")
            day("Dnevna karta", "8203", price = 150, until = 15, untilSat = null)
        },
        city("indjija", "Inđija", 45.0482, 20.0817, radiusKm = 5.0, verified = false) {
            z("Zelena (ekstra) zona – uži centar", "9220", max = 120, price = 49, hours = "Pon–pet 07–21, vikend 07–14")
            z("I zona (crvena)", "9221", price = 49, hours = null)
            z("II zona (žuta)", "9222", price = 49, hours = null)
        },
        city("novi-pazar", "Novi Pazar", 43.1367, 20.5122, verified = false) {
            z("Ekstra zona", "8630", max = 120, hours = "Pon–sub 07–21")
            z("I zona (crvena)", "8631", max = 120, hours = "Pon–sub 07–21")
            z("II zona (žuta)", "8632", hours = "Pon–sub 07–21")
            day("Dnevna karta – II zona", "8634", untilSat = 21)
        },
        city("obrenovac", "Obrenovac", 44.6549, 20.2003, radiusKm = 6.0) {
            z("Crvena zona (I)", "9871", max = 120, price = 60, hours = null)
            z("Žuta zona (II)", "9872", price = 50, hours = null)
            day("Dnevna karta (označena parkirališta)", "9870")
        },
        city("lazarevac", "Lazarevac", 44.3853, 20.2557, radiusKm = 6.0) {
            z("I zona (crvena)", "9281", price = 51.75)
        },
        city("backa-palanka", "Bačka Palanka", 45.2497, 19.3917) {
            val h = "Pon–pet 07–20, sub 07–14"
            z("Ekstra zona (crvena)", "8420", price = 60, hours = h)
            z("I zona (žuta)", "8421", price = 45, hours = h)
            z("II zona (plava)", "8422", price = 30, hours = h)
            day("Višesatna karta (određena parkirališta)", "8423", price = 105, until = 20)
        },
        city("vrbas", "Vrbas", 45.5717, 19.6403, verified = false) {
            z("Žuta zona", "8301", price = 50, hours = null)
            z("Plava zona", "8302", price = 35, hours = null)
            day("Dnevna karta – plava", "8303", price = 120)
        },
        city("ruma", "Ruma", 45.0080, 19.8220, verified = false) {
            z("Zona I (crvena)", "9721", price = 55, hours = null)
            day("Dnevna karta – Zona I", "9722", price = 117)
            day("Dnevna karta – Zona II", "9723", price = 90)
        },
        city("smederevska-palanka", "Smederevska Palanka", 44.3655, 20.9590, verified = false) {
            z("Zona I (crvena)", "8260", max = 120, price = 38, hours = null)
            z("Zona II (žuta)", "8261", price = 40, hours = null)
            day("Dnevna karta (obe zone)", "8262", price = 250)
        },
    ).sortedBy { it.name.stripSerbianDiacritics() }

    fun byId(id: String?): City? = all.find { it.id == id }
}
