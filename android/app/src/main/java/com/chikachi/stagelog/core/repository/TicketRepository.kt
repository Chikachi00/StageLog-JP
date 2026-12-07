package com.chikachi.stagelog.core.repository

import com.chikachi.stagelog.core.database.TicketApplicationDao
import com.chikachi.stagelog.core.database.toDomain
import com.chikachi.stagelog.core.database.toEntity
import com.chikachi.stagelog.core.model.SampleTickets
import com.chikachi.stagelog.core.model.TicketApplication
import com.chikachi.stagelog.core.network.SupabaseService
import com.chikachi.stagelog.core.notifications.TicketReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TicketRepository @Inject constructor(
    private val ticketDao: TicketApplicationDao,
    private val supabaseService: SupabaseService,
    private val reminderScheduler: TicketReminderScheduler,
) {
    val tickets: Flow<List<TicketApplication>> = ticketDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun getById(id: String): TicketApplication? = ticketDao.getById(id)?.toDomain()

    suspend fun saveTicket(ticket: TicketApplication): TicketApplication {
        val now = Instant.now().toString()
        val normalizedGroupKey = ticket.ticketGroupKey.ifBlank {
            "${ticket.eventTitle.trim().lowercase()}_${ticket.eventDate.trim()}"
        }
        val computedDisplay = if (ticket.amountDisplay > 0.0) {
            ticket.amountDisplay
        } else {
            ticket.amountOriginal * ticket.exchangeRateToDisplay
        }
        val resolved = ticket.copy(
            id = ticket.id.ifBlank { UUID.randomUUID().toString() },
            ticketGroupKey = normalizedGroupKey,
            amountDisplay = computedDisplay,
            createdAt = ticket.createdAt.ifBlank { now },
            updatedAt = now,
        )
        ticketDao.upsert(resolved.toEntity())
        reminderScheduler.scheduleForTicket(resolved)
        supabaseService.upsertCloudTicket(resolved)
        return resolved
    }

    suspend fun deleteTicket(id: String) {
        ticketDao.deleteById(id)
        reminderScheduler.cancelForTicket(id)
        supabaseService.deleteCloudTicket(id)
    }

    suspend fun loadSampleTickets() {
        val now = Instant.now().toString()
        val stamped = SampleTickets.list.map { it.copy(createdAt = now, updatedAt = now) }
        ticketDao.upsertAll(stamped.map { it.toEntity() })
        stamped.forEach { reminderScheduler.scheduleForTicket(it) }
    }

    suspend fun fetchCloudTickets(): Result<List<TicketApplication>> = supabaseService.fetchCloudTickets()

    suspend fun countLocalOnlyRealTickets(cloudIds: Set<String>): Int {
        val local = ticketDao.getAllSnapshot()
        return local.count { !it.id.startsWith("sample-") && it.id !in cloudIds }
    }

    suspend fun applyCloudOverwrite(cloudTickets: List<TicketApplication>): Int {
        val previous = ticketDao.getAllSnapshot()
        previous.forEach { reminderScheduler.cancelForTicket(it.id) }
        ticketDao.deleteAll()
        if (cloudTickets.isNotEmpty()) {
            ticketDao.upsertAll(cloudTickets.map { it.toEntity() })
            cloudTickets.forEach { reminderScheduler.scheduleForTicket(it) }
        }
        return cloudTickets.size
    }

    suspend fun applyCloudMergeUpload(cloudTickets: List<TicketApplication>): Int {
        val cloudIds = cloudTickets.map { it.id }.toSet()
        val local = ticketDao.getAllSnapshot().map { it.toDomain() }
        local.filter { it.id.startsWith("sample-") }.forEach {
            ticketDao.deleteById(it.id)
            reminderScheduler.cancelForTicket(it.id)
        }
        val localOnlyReal = local.filter { !it.id.startsWith("sample-") && it.id !in cloudIds }
        localOnlyReal.forEach { supabaseService.upsertCloudTicket(it) }
        if (cloudTickets.isNotEmpty()) {
            ticketDao.upsertAll(cloudTickets.map { it.toEntity() })
            cloudTickets.forEach { reminderScheduler.scheduleForTicket(it) }
        }
        return cloudTickets.size + localOnlyReal.size
    }

    suspend fun syncFromCloud(): Result<Int> = supabaseService.fetchCloudTickets().map { cloudTickets ->
        applyCloudOverwrite(cloudTickets)
    }
}
