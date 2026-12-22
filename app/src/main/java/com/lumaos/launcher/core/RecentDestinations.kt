package com.lumaos.launcher.core

/** Bounded recent-destination history and Home/Work lookup helpers. Never fabricates places. */
data class QuickPoi(val label: String, val query: String, val osmTag: String)

val QUICK_POIS = listOf(
    QuickPoi("Fuel", "fuel", "amenity:fuel"),
    QuickPoi("Parking", "parking", "amenity:parking"),
    QuickPoi("Coffee", "cafe", "amenity:cafe"),
    QuickPoi("Food", "restaurant", "amenity:restaurant"),
    QuickPoi("Hospital", "hospital", "amenity:hospital"),
    QuickPoi("EV Charge", "charging station", "amenity:charging_station")
)

object RecentDestinationsPolicy {
    const val MAX_RECENTS = 10

    fun record(existing: List<Destination>, added: Destination, maxItems: Int = MAX_RECENTS): List<Destination> {
        if (added.name.isBlank() || maxItems < 1) return existing.take(maxItems.coerceAtLeast(0))
        val clean = added.copy(name = added.name.trim().take(100), address = added.address.trim().take(180))
        val filtered = existing.filterNot {
            distance(it.point, clean.point) < 15.0 && it.name.equals(clean.name, ignoreCase = true)
        }
        return (listOf(clean) + filtered).take(maxItems)
    }

    fun findShortcut(places: List<Pair<String, Destination>>, label: String): Destination? {
        val target = label.trim()
        if (target.isEmpty()) return null
        return places.firstOrNull { (category, _) -> category.equals(target, ignoreCase = true) }?.second
            ?: places.firstOrNull { (_, dest) -> dest.name.equals(target, ignoreCase = true) }?.second
    }
}
