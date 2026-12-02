package com.orcun.tercuman

/**
 * Saved addresses for taxis (hotel, a restaurant, the airport terminal): typed once by the owner, shown full screen
 * to the driver with "please take me to" in Arabic and English. Stored as one string in preferences. Pure.
 */
object Places {

    data class Place(val name: String, val address: String)

    fun encode(places: List<Place>): String =
        places.joinToString("\n") { "${clean(it.name)}\t${clean(it.address)}" }

    fun decode(s: String?): List<Place> = s.orEmpty().lineSequence()
        .map { it.split('\t') }
        .filter { it.size == 2 && it[0].isNotBlank() }
        .map { Place(it[0], it[1]) }
        .toList()

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').trim()

    /** The card a driver reads: request in Arabic and English, then the place and its address. */
    fun card(p: Place): String = buildString {
        appendLine("من فضلك خذني إلى:")
        appendLine("Please take me to:")
        appendLine()
        appendLine(p.name)
        if (p.address.isNotBlank() && p.address != p.name) append(p.address)
    }.trim()

    /** Adds or replaces (same name, ignoring case) and keeps the newest first. */
    fun upsert(places: List<Place>, p: Place): List<Place> {
        val c = Place(clean(p.name), clean(p.address))
        return listOf(c) + places.filterNot { clean(it.name).equals(c.name, ignoreCase = true) }
    }
}
