package com.ramzez.goodnews

import java.text.Collator
import java.util.Locale
import java.util.UUID

enum class AreaType(val label: String, val groupLabel: String, val addressLabel: String) {
    APARTMENTS("Многоэтажные дома", "дом", "Квартира"),
    PRIVATE("Частный сектор", "улицу", "Дом")
}

data class Zone(
    val number: Int,
    val type: AreaType,
    val step: Int,
    // Older backups omit this flag and retain the standard number range.
    val customStep: Boolean? = null
)

internal fun allowsTerritoryStart(number: Int, step: Int, customStep: Boolean): Boolean =
    number > 0 && step > 0 && (customStep || number <= step)
data class Territory(val zoneNumber: Int, val start: Int, val groups: List<AddressGroup> = emptyList()) {
    val hasVisits get() = groups.any { it.hasVisits }
}
data class AddressGroup(val label: String, val addresses: List<Address> = emptyList()) {
    val hasVisits get() = addresses.any { it.visits.isNotEmpty() }
    fun next(start: Int, step: Int): Long {
        val lastAutomatic = addresses.asSequence().filterNot { it.addedManually }.maxOfOrNull { it.number }
        val occupied = addresses.mapTo(mutableSetOf()) { it.number }
        var candidate = lastAutomatic?.toLong()?.plus(step) ?: start.toLong()
        while (candidate <= Int.MAX_VALUE && candidate.toInt() in occupied) {
            candidate += step
        }
        return candidate
    }
}
data class Address(
    val number: Int,
    val name: String = "",
    val visits: List<Visit> = emptyList(),
    // null uses the most recent language result. An empty override hides it from the card.
    val languageOverride: String? = null,
    val personOverride: PersonDetails? = null,
    val addedManually: Boolean = false
) {
    val hasFirstConversation get() = canRecordRepeat()

    fun canRecordRepeat(excludingVisitId: String? = null): Boolean =
        visits.any { it.id != excludingVisitId && it.type == VisitType.FIRST && it.conversation }
    val history get() = visits.sortedByDescending { it.at }
    private val latestLanguageVisit: Visit?
        get() = visits.asReversed().asSequence()
            .filter { it.recordedLanguage != null }
            .maxByOrNull { it.at }
    val foreignLanguage: String?
        get() = (languageOverride ?: latestLanguageVisit?.recordedLanguage)?.takeIf { it.isNotBlank() }
    val personDetails: PersonDetails
        get() = personOverride ?: history.asSequence()
            .filter { it.conversation }.map { it.personDetails }
            .firstOrNull { it != PersonDetails() } ?: PersonDetails()
    val nextType get() = if (hasFirstConversation) VisitType.REPEAT else VisitType.FIRST

    fun withNewVisit(visit: Visit): Address {
        val updatesLanguage = visit.recordedLanguage != null &&
            visit.at >= (latestLanguageVisit?.at ?: Long.MIN_VALUE)
        return copy(visits = visits + visit, languageOverride = if (updatesLanguage) null else languageOverride)
    }
}

private val Visit.recordedLanguage: String?
    get() = detail?.trim()?.takeIf { it.isNotEmpty() && VisitResult.LANGUAGE.label in marks }

enum class VisitType(val label: String) {
    ATTEMPT("Быстрая отметка"), FIRST("Первое посещение"), REPEAT("Повторное посещение")
}
enum class Interlocutor(val label: String) {
    MAN("Мужчина"), WOMAN("Женщина"), COUPLE("Пара")
}

data class PersonDetails(
    val interlocutor: Interlocutor? = null,
    val age: Int? = null,
    val partnerAge: Int? = null
) {
    fun withInterlocutor(value: Interlocutor?): PersonDetails = when {
        value == interlocutor -> this
        value == Interlocutor.COUPLE && interlocutor == Interlocutor.WOMAN -> PersonDetails(value, partnerAge = age)
        value == Interlocutor.COUPLE && interlocutor == null -> PersonDetails(value)
        interlocutor == Interlocutor.COUPLE && value == Interlocutor.WOMAN -> PersonDetails(value, age = partnerAge)
        else -> PersonDetails(value, age)
    }
}

data class Visit(
    val type: VisitType,
    val conversation: Boolean,
    val marks: List<String>,
    val notes: String = "",
    val at: Long = System.currentTimeMillis(),
    val id: String = UUID.randomUUID().toString(),
    val detail: String? = null,
    val interlocutor: Interlocutor? = null,
    val maleAge: Int? = null,
    val femaleAge: Int? = null,
    val unknownAge: Int? = null
) {
    val personDetails: PersonDetails
        get() = PersonDetails(
            interlocutor,
            age = when (interlocutor) {
                Interlocutor.MAN, Interlocutor.COUPLE -> maleAge
                Interlocutor.WOMAN -> femaleAge
                null -> unknownAge
            },
            partnerAge = femaleAge.takeIf { interlocutor == Interlocutor.COUPLE }
        )
}
data class TerritoryData(
    val zones: List<Zone> = emptyList(),
    val territories: List<Territory> = emptyList(),
    val apartmentStep: Int = 50,
    val privateStep: Int = 20,
    val secondApartmentStep: Int? = null
) {
    val apartmentSteps: List<Int>
        get() = listOf(apartmentStep, secondApartmentStep ?: if (apartmentStep == 100) 50 else 100)

    internal fun withoutTerritory(index: Int): TerritoryData =
        copy(territories = territories.filterIndexed { position, _ -> position != index })
            .withoutUnusedZones()

    internal fun withoutUnusedZones(): TerritoryData {
        val activeZoneNumbers = territories.mapTo(mutableSetOf()) { it.zoneNumber }
        return copy(zones = zones.filter { it.number in activeZoneNumbers })
    }
}

enum class VisitResult(val label: String, val detailLabel: String? = null) {
    ABSENT("Нет дома"),
    NO_INTEREST("Нет интереса"),
    NO_TIME("Нет времени"),
    NO_ANSWER("Есть дома, но не открывает"),
    INTERCOM("Домофон", "Результат разговора"),
    LETTER("Письмо", "О чём письмо или открытка"),
    LANGUAGE("Иностранный язык", "Какой язык"),
    REFUSAL("Отказ"),
    RUDE_REFUSAL("Грубый отказ"),
    ALWAYS_CLOSED("Всегда закрыто"),
    NON_RESIDENTIAL("Нежилой"),
    OTHER("Другое", "Укажите свой вариант");

    companion object {
        val quickOptions = entries.filterNot { it == LANGUAGE }

        fun fromStored(label: String?): VisitResult? = when (label) {
            "Оставил письмо" -> LETTER
            "Дома, но не открыли" -> NO_ANSWER
            else -> entries.firstOrNull { it.label == label }
        }
    }
}

fun Visit.resultSummary(): String =
    marks.joinToString(" · ") { VisitResult.fromStored(it)?.label ?: it }.ifBlank { type.label }

internal val Address.personName: String
    get() = name.ifBlank { "Имя не указано" }

internal data class PersonAddress(
    val territoryIndex: Int,
    val groupIndex: Int,
    val addressIndex: Int,
    val address: Address,
    val zone: Zone,
    val start: Int,
    val groupLabel: String
)

internal fun TerritoryData.people(): List<PersonAddress> {
    val zonesByNumber = zones.associateBy { it.number }
    val collator = Collator.getInstance(Locale.forLanguageTag("ru-RU"))
    return buildList {
        territories.forEachIndexed { territoryIndex, territory ->
            val zone = zonesByNumber[territory.zoneNumber] ?: return@forEachIndexed
            territory.groups.forEachIndexed { groupIndex, group ->
                group.addresses.forEachIndexed { addressIndex, address ->
                    if (address.hasFirstConversation) {
                        add(PersonAddress(territoryIndex, groupIndex, addressIndex, address, zone, territory.start, group.label))
                    }
                }
            }
        }
    }.sortedWith(compareBy<PersonAddress> { it.address.name.isBlank() }
        .thenBy(collator) { it.address.name })
}

internal enum class AddressSort(val label: String) {
    NUMBER_ASC("Номер ↑"),
    NUMBER_DESC("Номер ↓"),
    NEWEST("Сначала недавние"),
    OLDEST("Сначала ранние")
}

internal const val UnvisitedLabel = "Ещё не посещали"

internal fun Visit?.outcomeLabels(): List<String> = when {
    this == null -> listOf(UnvisitedLabel)
    marks.isEmpty() -> listOf(type.label)
    else -> marks.map { VisitResult.fromStored(it)?.label ?: it }
}

internal fun orderedAddresses(
    addresses: List<Address>, sort: AddressSort, outcomes: Collection<String>
): List<IndexedValue<Address>> {
    val latest = addresses.map { it.visits.maxByOrNull(Visit::at) }
    val byNumber = compareBy<IndexedValue<Address>> { it.value.number }
    val comparator = when (sort) {
        AddressSort.NUMBER_ASC -> byNumber
        AddressSort.NUMBER_DESC -> byNumber.reversed()
        AddressSort.NEWEST, AddressSort.OLDEST -> {
            val dates = if (sort == AddressSort.NEWEST) reverseOrder<Long>() else naturalOrder<Long>()
            compareBy<IndexedValue<Address>, Long?>(nullsLast(dates)) { latest[it.index]?.at }
                .then(byNumber)
        }
    }
    return addresses.withIndex()
        .filter { outcomes.isEmpty() || latest[it.index].outcomeLabels().any(outcomes::contains) }
        .sortedWith(comparator)
}

internal fun AddressGroup.buildingAddress(): Pair<String, String?> {
    val separator = ", дом "
    return label.substringBeforeLast(separator) to
        label.substringAfterLast(separator, "").ifBlank { null }
}

internal fun orderedAddressGroups(groups: List<AddressGroup>, type: AreaType): List<IndexedValue<AddressGroup>> {
    val indexed = groups.withIndex().toList()
    if (type != AreaType.APARTMENTS) return indexed

    val collator = Collator.getInstance(Locale.forLanguageTag("ru-RU"))
    return indexed.sortedWith { first, second ->
        val (firstStreet, firstHouse) = first.value.buildingAddress()
        val (secondStreet, secondHouse) = second.value.buildingAddress()
        val streetOrder = collator.compare(firstStreet.withoutStreetPrefix(), secondStreet.withoutStreetPrefix())
        if (streetOrder != 0) streetOrder else {
            val firstNumber = firstHouse?.takeWhile(Char::isDigit)?.toIntOrNull() ?: Int.MAX_VALUE
            val secondNumber = secondHouse?.takeWhile(Char::isDigit)?.toIntOrNull() ?: Int.MAX_VALUE
            val houseOrder = firstNumber.compareTo(secondNumber)
            if (houseOrder != 0) houseOrder else collator.compare(firstHouse.orEmpty(), secondHouse.orEmpty())
        }
    }
}

internal fun String.withoutStreetPrefix(): String =
    if (startsWith("ул.", ignoreCase = true)) drop(3).trimStart() else this

internal fun AddressGroup.visitProgressLabel(): String {
    val visited = addresses.count { it.visits.isNotEmpty() }
    return if (visited == 0) "Без посещений" else "Посетили $visited из ${addresses.size}"
}

internal fun addressSequenceLabel(start: Int, step: Int): String =
    (0..3).joinToString("  →  ") { (start.toLong() + step.toLong() * it).toString() }
