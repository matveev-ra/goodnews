package com.ramzez.goodnews

import java.util.UUID

enum class AreaType(val label: String, val groupLabel: String, val addressLabel: String) {
    APARTMENTS("Многоэтажные дома", "дом", "Квартира"),
    PRIVATE("Частный сектор", "улицу", "Дом")
}

data class Zone(val number: Int, val type: AreaType, val step: Int)
data class Territory(val zoneNumber: Int, val start: Int, val groups: List<AddressGroup> = emptyList())
data class AddressGroup(val label: String, val addresses: List<Address> = emptyList()) {
    fun next(start: Int, step: Int): Long =
        addresses.maxOfOrNull { it.number }?.toLong()?.plus(step) ?: start.toLong()
}
data class Address(val number: Int, val name: String = "", val visits: List<Visit> = emptyList()) {
    val hasConversation get() = visits.any { it.conversation }
    val history get() = visits.sortedByDescending { it.at }
    val nextType get() = if (hasConversation) VisitType.REPEAT else VisitType.FIRST
}
enum class VisitType(val label: String) {
    ATTEMPT("Быстрая отметка"), FIRST("Первое посещение"), REPEAT("Повторное посещение")
}
data class Visit(
    val type: VisitType,
    val conversation: Boolean,
    val marks: List<String>,
    val notes: String = "",
    val at: Long = System.currentTimeMillis(),
    val id: String = UUID.randomUUID().toString()
)
data class TerritoryData(
    val zones: List<Zone> = emptyList(),
    val territories: List<Territory> = emptyList(),
    val apartmentStep: Int = 50,
    val privateStep: Int = 20
) {
    fun defaultStep(type: AreaType) = if (type == AreaType.APARTMENTS) apartmentStep else privateStep
}

val visitMarks = listOf(
    "Нет дома", "Дома, но не открыли", "Нет времени", "Нет интереса",
    "Оставил письмо", "Оставил буклеты", "Иностранный язык", "Отказ", "Не существует"
)
