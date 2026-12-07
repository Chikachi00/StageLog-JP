package com.chikachi.stagelog.core.data

import android.content.Context
import com.chikachi.stagelog.core.model.BuiltInVenue
import com.chikachi.stagelog.core.model.BuiltInVenuesCatalog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BuiltInVenueStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
) {
    private val catalog: BuiltInVenuesCatalog by lazy {
        runCatching {
            val raw = context.assets.open("venues.json").bufferedReader().use { it.readText() }
            json.decodeFromString<BuiltInVenuesCatalog>(raw)
        }.getOrDefault(BuiltInVenuesCatalog())
    }

    fun getAll(): List<BuiltInVenue> = catalog.venues

    fun search(query: String): List<BuiltInVenue> {
        if (query.isBlank()) return catalog.venues
        return catalog.venues
            .mapNotNull { venue ->
                val score = venue.matchScore(query)
                if (score > 0) venue to score else null
            }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    fun findById(id: String): BuiltInVenue? =
        catalog.venues.firstOrNull { it.id == id }
}
