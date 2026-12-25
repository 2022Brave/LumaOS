package com.lumaos.launcher.core

enum class Provider(val label: String, val packageName: String?, private val aliases: Set<String> = emptySet()) {
    NATIVE("LumaOS", null),
    GOOGLE("Google Maps", "com.google.android.apps.maps"),
    WAZE("Waze", "com.waze"),
    MAPPLS("Mappls", "com.mmi.maps", setOf("com.mapmyindia.maps"));
    fun matchesPackage(pkg: String): Boolean = packageName == pkg || pkg in aliases
    companion object { fun fromPackage(p: String) = entries.firstOrNull { it.matchesPackage(p) } }
}
data class Coordinates(val lat: Double, val lon: Double) {
    init { require(lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0) }
}
data class Destination(val name: String, val address: String, val point: Coordinates)
data class Fix(val point: Coordinates, val accuracyM: Float, val speedKmh: Float?, val receivedAtMs: Long, val bearing: Float? = null) {
    fun usable(nowMs: Long) = accuracyM.isFinite() && accuracyM in 0f..50f && nowMs-receivedAtMs in 0..10000L
}
/** The caller supplies the live elapsed-realtime reading, not the fix timestamp. */
fun currentDisplayFix(fix:Fix?,tick:Long,clock:Long):Fix?=fix?.takeIf{it.usable(maxOf(tick,clock))}
data class Guidance(val provider: Provider, val key: String, val title: String, val detail: String, val postedAt: Long)
data class NotificationSample(val pkg: String, val key: String, val category: String?, val channel: String?, val ongoing: Boolean, val summary: Boolean, val title: String, val detail: String, val postedAt: Long)
/** Truthful fields extracted only when explicitly present in external notification text. */
data class ExternalTelemetry(val distanceLabel: String? = null, val durationLabel: String? = null, val etaLabel: String? = null)
/** A single atomic view of external sessions, including active but unselected providers. */
data class ExternalNavigationSession(val active:Boolean=false,val guidance:Guidance?=null,val activeProviders:Set<Provider> = emptySet())
class GuidanceRefreshHealth(private val staleAfter:Int=3){
    init{require(staleAfter>0)}
    var consecutiveFailures=0
        private set
    fun failed():Boolean{consecutiveFailures++;return consecutiveFailures>=staleAfter}
    fun recovered(){consecutiveFailures=0}
}
private val EXTERNAL_TURN_PATTERN = Regex(
    """\b(turn|keep|stay|bear|take|exit|merge|roundabout|continue|u.turn|head|arrive|arriving|destination|ramp|flyover|underpass|service road|towards|via)\b""",
    RegexOption.IGNORE_CASE
)
private val EXTERNAL_DISTANCE_PATTERN = Regex(
    """\b\d+(?:[.,]\d+)?\s*(?:m|km|mi|ft|yd|metres|meters|kilometres|kilometers|min|mins|hr|hrs|hour|hours)\b""",
    RegexOption.IGNORE_CASE
)
private val EXTERNAL_STEP_DISTANCE_PATTERN = Regex(
    """\b(\d+(?:[.,]\d+)?\s*(?:km|m|mi|ft|metres|meters|kilometres|kilometers))\b""",
    RegexOption.IGNORE_CASE
)
private val EXTERNAL_DURATION_PATTERN = Regex(
    """\b(\d+\s*(?:hr|hrs|h)\s*\d*\s*(?:min|mins|m)?|\d+\s*(?:min|mins))\b""",
    RegexOption.IGNORE_CASE
)
private val EXTERNAL_ETA_PATTERN = Regex(
    """\b(?:ETA\s*[:·-]?\s*|arrive\s*(?:at\s*)?)(\d{1,2}:\d{2}(?:\s*[AP]M)?)\b""",
    RegexOption.IGNORE_CASE
)
fun parseExternalTelemetry(guidance: Guidance): ExternalTelemetry {
    val combined = "${guidance.title} · ${guidance.detail}"
    val dist = EXTERNAL_STEP_DISTANCE_PATTERN.find(guidance.title)?.groupValues?.get(1)
        ?: EXTERNAL_STEP_DISTANCE_PATTERN.find(guidance.detail)?.groupValues?.get(1)
    val duration = EXTERNAL_DURATION_PATTERN.find(combined)?.groupValues?.get(1)?.trim()
    val eta = EXTERNAL_ETA_PATTERN.find(combined)?.groupValues?.get(1)?.trim()
    return ExternalTelemetry(dist?.trim(), duration, eta)
}
private val GENERIC_NAV_TITLES = setOf(
    "maps", "google maps", "waze", "mappls", "mapmyindia", "mapmyindia maps",
    "navigation", "navigating", "turn-by-turn"
)
/** True when a notification title is merely the app label or placeholder rather than a manoeuvre/road. */
fun isGenericNavTitle(title: String): Boolean {
    val norm = title.trim().lowercase(java.util.Locale.ROOT)
    return norm.isBlank() || norm in GENERIC_NAV_TITLES
}
object GuidanceReducer {
    fun parse(s: NotificationSample): Guidance? {
        val p = Provider.fromPackage(s.pkg) ?: return null
        if (s.summary || !s.ongoing || s.category in listOf("message","promo","recommendation","social","email","call")) return null
        val channel = s.channel.orEmpty().lowercase()
        val explicit=s.category=="navigation"||channel.contains("navigation")||channel.contains("directions")||channel.contains("turn_by_turn")||channel.contains("turn-by-turn")
        val text=s.title+" "+s.detail
        val turn=EXTERNAL_TURN_PATTERN.containsMatchIn(text)
        val distance=EXTERNAL_DISTANCE_PATTERN.containsMatchIn(text)
        if(!explicit && !(s.category in listOf(null,"service","status","progress") && turn && distance))return null
        val title = s.title.trim().ifBlank{s.detail.trim()}.take(180)
        val detail = s.detail.trim().take(260).takeUnless{it==title}.orEmpty()
        if (title.isBlank() && detail.isBlank()) return null
        return Guidance(p,s.key,title,detail,s.postedAt)
    }
    // Active notification snapshots, not guesses from GPS. Multiple providers are never merged.
    fun session(samples: List<NotificationSample>, preferred: Provider? = null): ExternalNavigationSession {
        val candidates = samples.mapNotNull(::parse)
        val providers = candidates.mapTo(linkedSetOf()) { it.provider }
        val selected = candidates.filter { it.provider == preferred }.maxByOrNull { it.postedAt }
            ?: if(preferred==null)candidates.maxByOrNull { it.postedAt } else null
        return ExternalNavigationSession(candidates.isNotEmpty(),selected,providers)
    }
    fun choose(samples: List<NotificationSample>, preferred: Provider? = null): Guidance? = session(samples,preferred).guidance
}

// "Arrive 13:56" is a clock for the journey, not an arrival manoeuvre.
// A conflicting turn in the other field still suppresses the hint.
private val ARRIVAL_CLOCK = Regex("""^arrive\s*(?:at\s*)?\d{1,2}:\d{2}\b""",RegexOption.IGNORE_CASE)
private fun externalGlyph(text:String):ManoeuvreGlyph =
    if(ARRIVAL_CLOCK.containsMatchIn(text.trimStart()))ManoeuvreGlyph.UNKNOWN else manoeuvreGlyph(text)

/** Derive a presentation hint only from explicitly reported guidance text. */
fun externalManoeuvreGlyph(guidance:Guidance):ManoeuvreGlyph{
    val title=externalGlyph(guidance.title)
    val detail=externalGlyph(guidance.detail)
    return when{
        title==ManoeuvreGlyph.UNKNOWN->detail
        detail==ManoeuvreGlyph.UNKNOWN||detail==title->title
        else->ManoeuvreGlyph.UNKNOWN
    }
}
