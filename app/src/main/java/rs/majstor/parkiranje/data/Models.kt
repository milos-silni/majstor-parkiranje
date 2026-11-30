package rs.majstor.parkiranje.data

import kotlinx.serialization.Serializable

@Serializable
data class Plate(
    val id: String,
    val area: String,      // registarsko područje, npr. "BG"
    val number: String,    // 3-5 cifara
    val letters: String,   // 2 slova
    val label: String = "",
) {
    val display: String get() = "$area $number-$letters"

    /** Tekst SMS poruke: tablica bez razmaka i crtica, npr. BG123AB. */
    fun smsText(stripDiacritics: Boolean): String {
        val raw = (area + number + letters).uppercase()
        return if (stripDiacritics) raw.stripSerbianDiacritics() else raw
    }
}

data class Zone(
    val id: String,
    val name: String,
    val sms: String,
    /** Trajanje jedne SMS karte u minutima. */
    val durationMin: Int,
    /** Maksimalno ukupno zadržavanje (uključujući produženja), ako je ograničeno. */
    val maxStayMin: Int? = null,
    val priceRsd: Int? = null,
    val hours: String? = null,
    val color: Long = 0xFF607D8B,
    val note: String? = null,
    /** Dnevna karta: važi do ovog sata radnim danom (null = satna karta). */
    val dayUntilHour: Int? = null,
    /** Dnevna karta subotom (null = subotom se ne naplaćuje / do istog sata). */
    val dayUntilHourSat: Int? = null,
) {
    val isDayTicket: Boolean get() = dayUntilHour != null

    /** Trenutak isteka karte kupljene u [now]. */
    fun expiryFrom(now: Long): Long {
        if (!isDayTicket) return now + durationMin * 60_000L
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = now }
        val sat = cal.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.SATURDAY
        val hour = if (sat) (dayUntilHourSat ?: dayUntilHour!!) else dayUntilHour!!
        cal.set(java.util.Calendar.HOUR_OF_DAY, hour)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        // Kupljena posle kraja naplate: važi do kraja naplate sledećeg dana (približno + 24h).
        if (cal.timeInMillis <= now) cal.add(java.util.Calendar.DAY_OF_MONTH, 1)
        return cal.timeInMillis
    }
}

data class City(
    val id: String,
    val name: String,
    val lat: Double,
    val lng: Double,
    val zones: List<Zone>,
    /** Radijus (km) oko centra u kom smatramo da je korisnik u ovom gradu. */
    val radiusKm: Double = 10.0,
    /** true ako su brojevi provereni na zvaničnom izvoru. */
    val verified: Boolean = true,
)

enum class SessionStatus { SENDING, ACTIVE, FAILED }

@Serializable
data class ParkingSession(
    val id: String,
    val plateText: String,
    val plateDisplay: String,
    val cityId: String,
    val cityName: String,
    val zoneId: String,
    val zoneName: String,
    val sms: String,
    val durationMin: Int,
    val maxStayMin: Int? = null,
    /** Početak prve karte (za proveru maksimalnog zadržavanja). */
    val firstStartedAt: Long,
    val expiresAt: Long,
    val status: SessionStatus,
    val extensions: Int = 0,
    /** Produženje čeka potvrdu da je SMS poslat. */
    val pendingExtension: Boolean = false,
    val dayTicket: Boolean = false,
) {
    /** Novi rok važenja ako se karta sada produži. */
    fun extendedExpiry(now: Long = System.currentTimeMillis()): Long =
        maxOf(now, expiresAt) + durationMin * 60_000L

    fun canExtend(now: Long = System.currentTimeMillis()): Boolean {
        if (dayTicket) return status == SessionStatus.FAILED
        val max = maxStayMin ?: return true
        // Ako je karta istekla, nova karta počinje iznova.
        if (expiresAt <= now) return true
        return extendedExpiry(now) - firstStartedAt <= max * 60_000L
    }

    /** Karta je istekla nakon što je iskorišćeno maksimalno vreme u zoni (treba pomeriti vozilo). */
    fun reachedMaxStay(): Boolean {
        if (dayTicket) return true
        val max = maxStayMin ?: return false
        return expiresAt - firstStartedAt + durationMin * 60_000L > max * 60_000L
    }
}

/** Mesto gde je korisnik platio parking — za predlog zone sledeći put na istom mestu. */
@Serializable
data class ParkSpot(
    val lat: Double,
    val lng: Double,
    val cityId: String,
    val zoneId: String,
    val at: Long,
)

@Serializable
data class Settings(
    val reminderLeadMin: Int = 10,
    /** true = aplikacija šalje SMS direktno; false = otvara SMS aplikaciju. */
    val sendDirect: Boolean = true,
    val stripDiacritics: Boolean = false,
)

fun String.stripSerbianDiacritics(): String = this
    .replace("Č", "C").replace("Ć", "C").replace("Š", "S").replace("Ž", "Z").replace("Đ", "DJ")
    .replace("č", "c").replace("ć", "c").replace("š", "s").replace("ž", "z").replace("đ", "dj")

private val latinToCyrillic = mapOf(
    'A' to 'А', 'B' to 'Б', 'V' to 'В', 'G' to 'Г', 'D' to 'Д', 'Đ' to 'Ђ', 'E' to 'Е',
    'Ž' to 'Ж', 'Z' to 'З', 'I' to 'И', 'J' to 'Ј', 'K' to 'К', 'L' to 'Л', 'M' to 'М',
    'N' to 'Н', 'O' to 'О', 'P' to 'П', 'R' to 'Р', 'S' to 'С', 'T' to 'Т', 'Ć' to 'Ћ',
    'U' to 'У', 'F' to 'Ф', 'H' to 'Х', 'C' to 'Ц', 'Č' to 'Ч', 'Š' to 'Ш',
)

fun String.toSerbianCyrillic(): String = map { latinToCyrillic[it.uppercaseChar()] ?: it }.joinToString("")

private val cyrillicToLatin = mapOf(
    'А' to "A", 'Б' to "B", 'В' to "V", 'Г' to "G", 'Д' to "D", 'Ђ' to "Đ", 'Е' to "E", 'Ж' to "Ž",
    'З' to "Z", 'И' to "I", 'Ј' to "J", 'К' to "K", 'Л' to "L", 'Љ' to "Lj", 'М' to "M", 'Н' to "N",
    'Њ' to "Nj", 'О' to "O", 'П' to "P", 'Р' to "R", 'С' to "S", 'Т' to "T", 'Ћ' to "Ć", 'У' to "U",
    'Ф' to "F", 'Х' to "H", 'Ц' to "C", 'Ч' to "Č", 'Џ' to "Dž", 'Ш' to "Š",
)

fun String.cyrillicToSerbianLatin(): String = buildString {
    for (ch in this@cyrillicToSerbianLatin) {
        val up = cyrillicToLatin[ch.uppercaseChar()]
        when {
            up == null -> append(ch)
            ch.isLowerCase() -> append(up.lowercase())
            else -> append(up)
        }
    }
}
