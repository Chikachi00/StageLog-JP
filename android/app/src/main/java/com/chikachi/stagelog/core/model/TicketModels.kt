package com.chikachi.stagelog.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class TicketPlatform(val id: String, val label: String) {
    EPLUS("eplus", "e+"),
    PIA("pia", "ぴあ"),
    LAWSON("lawson", "L-tike"),
    TICKETBOARD("ticketboard", "ticket board"),
    RAKUTEN("rakuten", "Rakuten"),
    OTHER("other", "其他");

    companion object {
        fun fromId(raw: String?): TicketPlatform =
            entries.firstOrNull { it.id == raw } ?: OTHER
    }
}

enum class TicketStatus(val id: String, val label: String) {
    PLANNED("planned", "计划申请"),
    APPLIED("applied", "已申请"),
    WAITING_RESULT("waiting_result", "待开奖"),
    WON("won", "中选待付款"),
    LOST("lost", "落选"),
    PAID("paid", "已付款"),
    ISSUED("issued", "已发券"),
    ATTENDED("attended", "已参战"),
    CANCELLED("cancelled", "已取消");

    val isPositive: Boolean
        get() = this == WON || this == PAID || this == ISSUED || this == ATTENDED

    companion object {
        fun fromId(raw: String?): TicketStatus =
            entries.firstOrNull { it.id == raw } ?: PLANNED
    }
}

enum class TicketRoundType(val id: String, val label: String) {
    FASTEST("fastest", "最速先行"),
    CD_SERIAL("cd_serial", "CD 抽选"),
    FC("fc", "FC 先行"),
    FIRST_LOTTERY("first_lottery", "一次抽选"),
    SECOND_LOTTERY("second_lottery", "二次抽选"),
    GENERAL("general", "一般发售"),
    OFFICIAL_RESALE("official_resale", "官方转票"),
    UPGRADE("upgrade", "升级席"),
    OTHER("other", "其他");

    companion object {
        fun fromId(raw: String?): TicketRoundType =
            entries.firstOrNull { it.id == raw } ?: OTHER
    }
}

@Serializable
data class TicketApplication(
    val id: String,
    val ticketGroupKey: String,
    val eventTitle: String,
    val artist: String,
    val venueId: String = "",
    val venueName: String = "",
    val city: String = "",
    val country: String = "Japan",
    val eventDate: String = "",
    val platform: String = TicketPlatform.EPLUS.id,
    val roundName: String = "",
    val roundType: String = TicketRoundType.FC.id,
    val status: String = TicketStatus.WAITING_RESULT.id,
    val applicationDate: String = "",
    val resultDate: String = "",
    val paymentDeadline: String = "",
    val issueDate: String = "",
    val ticketType: String = "",
    val appliedQuantity: Int = 1,
    val wonQuantity: Int = 0,
    val paidQuantity: Int = 0,
    val currency: String = "JPY",
    val displayCurrency: String = "CNY",
    val amountOriginal: Double = 0.0,
    val exchangeRateToDisplay: Double = 0.048,
    val amountDisplay: Double = 0.0,
    val companionName: String = "",
    val memo: String = "",
    val linkedEventId: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
) {
    fun platformEnum(): TicketPlatform = TicketPlatform.fromId(platform)
    fun statusEnum(): TicketStatus = TicketStatus.fromId(status)
    fun roundTypeEnum(): TicketRoundType = TicketRoundType.fromId(roundType)

    fun effectiveDisplayAmount(): Double =
        if (amountDisplay > 0.0) amountDisplay else amountOriginal * exchangeRateToDisplay
}

data class TicketShowGroup(
    val groupKey: String,
    val eventTitle: String,
    val artist: String,
    val venueName: String,
    val eventDate: String,
    val rounds: List<TicketApplication>,
) {
    val hasWonOrPaid: Boolean
        get() = rounds.any { it.statusEnum().isPositive }

    val totalPaidDisplay: Double
        get() = rounds.filter {
            val s = it.statusEnum()
            s == TicketStatus.PAID || s == TicketStatus.ISSUED || s == TicketStatus.ATTENDED
        }.sumOf { it.effectiveDisplayAmount() }
}

@Serializable
data class CloudTicketDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("ticket_group_key") val ticketGroupKey: String? = null,
    @SerialName("event_title") val eventTitle: String,
    val artist: String,
    @SerialName("venue_id") val venueId: String? = null,
    @SerialName("venue_name") val venueName: String? = null,
    val city: String? = null,
    val country: String? = null,
    @SerialName("event_date") val eventDate: String? = null,
    val platform: String,
    @SerialName("round_name") val roundName: String? = null,
    @SerialName("round_type") val roundType: String? = null,
    val status: String,
    @SerialName("application_date") val applicationDate: String? = null,
    @SerialName("result_date") val resultDate: String? = null,
    @SerialName("payment_deadline") val paymentDeadline: String? = null,
    @SerialName("issue_date") val issueDate: String? = null,
    @SerialName("ticket_type") val ticketType: String? = null,
    @SerialName("applied_quantity") val appliedQuantity: Int? = null,
    @SerialName("won_quantity") val wonQuantity: Int? = null,
    @SerialName("paid_quantity") val paidQuantity: Int? = null,
    val currency: String? = null,
    @SerialName("display_currency") val displayCurrency: String? = null,
    @SerialName("amount_original") val amountOriginal: Double? = null,
    @SerialName("exchange_rate_to_display") val exchangeRateToDisplay: Double? = null,
    @SerialName("amount_display") val amountDisplay: Double? = null,
    @SerialName("companion_name") val companionName: String? = null,
    val memo: String? = null,
    @SerialName("linked_event_id") val linkedEventId: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

object SampleTickets {
    val list: List<TicketApplication> = listOf(
        TicketApplication(
            id = "sample-ticket-1",
            ticketGroupKey = "aqours-finale-day2-2026-06-22",
            eventTitle = "Aqours Finale LoveLive! ~Eikyuu Stage~ Day 2",
            artist = "Aqours",
            venueId = "belluna-dome",
            venueName = "Belluna Dome",
            city = "Tokorozawa",
            country = "Japan",
            eventDate = "2026-06-22",
            platform = TicketPlatform.EPLUS.id,
            roundName = "BD 最速先行",
            roundType = TicketRoundType.FASTEST.id,
            status = TicketStatus.LOST.id,
            applicationDate = "2026-03-01",
            resultDate = "2026-03-22",
            appliedQuantity = 2,
            wonQuantity = 0,
            paidQuantity = 0,
            currency = "JPY",
            displayCurrency = "CNY",
            amountOriginal = 24000.0,
            exchangeRateToDisplay = 0.048,
            amountDisplay = 1152.0,
        ),
        TicketApplication(
            id = "sample-ticket-2",
            ticketGroupKey = "aqours-finale-day2-2026-06-22",
            eventTitle = "Aqours Finale LoveLive! ~Eikyuu Stage~ Day 2",
            artist = "Aqours",
            venueId = "belluna-dome",
            venueName = "Belluna Dome",
            city = "Tokorozawa",
            country = "Japan",
            eventDate = "2026-06-22",
            platform = TicketPlatform.EPLUS.id,
            roundName = "FC 一次抽选",
            roundType = TicketRoundType.FC.id,
            status = TicketStatus.WON.id,
            applicationDate = "2026-03-25",
            resultDate = "2026-04-12",
            paymentDeadline = "2026-12-10",
            issueDate = "2026-06-15",
            ticketType = "指定席",
            appliedQuantity = 2,
            wonQuantity = 2,
            paidQuantity = 0,
            currency = "JPY",
            displayCurrency = "CNY",
            amountOriginal = 24660.0,
            exchangeRateToDisplay = 0.048,
            amountDisplay = 1183.68,
            companionName = "Kanon",
            memo = "记得在 12/10 21:00 JST 前完成便利店或信用卡付款！",
        ),
        TicketApplication(
            id = "sample-ticket-3",
            ticketGroupKey = "mygo-budokan-2027-01-18",
            eventTitle = "MyGO!!!!! 8th LIVE「境界の彼方へ」",
            artist = "MyGO!!!!!",
            venueId = "nippon-budokan",
            venueName = "Nippon Budokan",
            city = "Tokyo",
            country = "Japan",
            eventDate = "2027-01-18",
            platform = TicketPlatform.PIA.id,
            roundName = "CD 封入最速先行",
            roundType = TicketRoundType.CD_SERIAL.id,
            status = TicketStatus.WAITING_RESULT.id,
            applicationDate = "2026-12-01",
            resultDate = "2026-12-15",
            paymentDeadline = "2026-12-19",
            ticketType = "特设指定席",
            appliedQuantity = 1,
            wonQuantity = 0,
            paidQuantity = 0,
            currency = "JPY",
            displayCurrency = "CNY",
            amountOriginal = 13200.0,
            exchangeRateToDisplay = 0.048,
            amountDisplay = 633.6,
        ),
    )
}
