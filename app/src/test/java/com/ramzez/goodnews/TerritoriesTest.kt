package com.ramzez.goodnews

import org.junit.Assert.assertEquals
import org.junit.Test

class TerritoriesTest {
    @Test
    fun deletingTheLastTerritoryReleasesTheZoneNumber() {
        val privateZone = Zone(7, AreaType.PRIVATE, 20)
        val apartmentZone = Zone(2, AreaType.APARTMENTS, 50)
        val first = Territory(7, 3)
        val second = Territory(7, 5)
        val other = Territory(2, 1)
        val data = TerritoryData(zones = listOf(privateZone, apartmentZone), territories = listOf(first, second, other))

        val oneLeft = data.withoutTerritory(0)
        assertEquals(listOf(second, other), oneLeft.territories)
        assertEquals(listOf(privateZone, apartmentZone), oneLeft.zones)

        val noneLeft = oneLeft.withoutTerritory(0)
        assertEquals(listOf(other), noneLeft.territories)
        assertEquals(listOf(apartmentZone), noneLeft.zones)
    }

    @Test
    fun firstAddressUsesAssignedNumberAndNextUsesZoneStep() {
        val group = AddressGroup("ул. Ленина, дом 12")
        assertEquals(5L, group.next(5, 50))
        val added = group.copy(addresses = listOf(Address(5), Address(55)))
        assertEquals(105L, added.next(5, 50))
        assertEquals(105L, group.copy(addresses = listOf(Address(5))).next(5, 100))
        assertEquals(23L, group.copy(addresses = listOf(Address(3))).next(3, 20))
    }

    @Test
    fun manualAddressesDoNotMoveTheStepSequenceButOccupiedNumbersAreSkipped() {
        val group = AddressGroup("ул. Мира, дом 12",
            listOf(Address(42, addedManually = true), Address(205, addedManually = true)))
        assertEquals(5L, group.next(5, 50))

        val occupied = group.copy(addresses = group.addresses +
            listOf(Address(5), Address(55, addedManually = true), Address(105, addedManually = true)))
        assertEquals(155L, occupied.next(5, 50))
        assertEquals(255L, occupied.copy(addresses = occupied.addresses + Address(155)).next(5, 50))
    }

    @Test
    fun addressFiltersUseLatestOutcomeAndKeepOriginalIndexes() {
        val missed = Visit(VisitType.ATTEMPT, false, listOf("Нет дома"), at = 1)
        val answered = Visit(VisitType.FIRST, true, emptyList(), at = 3)
        val letter = Visit(VisitType.ATTEMPT, false, listOf("Оставил письмо"), at = 2)
        val addresses = listOf(Address(42), Address(5, visits = listOf(missed, answered)),
            Address(55, visits = listOf(missed)), Address(105, visits = listOf(letter)))

        assertEquals(listOf(3, 2, 0, 1), orderedAddresses(addresses, AddressSort.NUMBER_DESC, emptyList()).map { it.index })
        assertEquals(listOf(1, 3, 2, 0), orderedAddresses(addresses, AddressSort.NEWEST, emptyList()).map { it.index })
        assertEquals(listOf(2, 3, 1, 0), orderedAddresses(addresses, AddressSort.OLDEST, emptyList()).map { it.index })
        assertEquals(listOf(3, 2, 0), orderedAddresses(addresses, AddressSort.NEWEST,
            listOf("Нет дома", "Письмо", UnvisitedLabel)).map { it.index })
    }

    @Test
    fun peopleListIncludesBothAreaTypesAndRequiresAFirstConversation() {
        val first = Visit(VisitType.FIRST, true, emptyList(), at = 1)
        val missed = Visit(VisitType.ATTEMPT, false, listOf("Нет дома"), at = 2)
        val apartments = AddressGroup("ул. Мира, дом 12",
            listOf(Address(5, visits = listOf(missed)), Address(42, "Анна", listOf(missed, first))))
        val houses = AddressGroup("Лесная", listOf(Address(3, visits = listOf(first))))
        val data = TerritoryData(
            zones = listOf(Zone(2, AreaType.APARTMENTS, 50), Zone(7, AreaType.PRIVATE, 20)),
            territories = listOf(Territory(2, 5, listOf(apartments)), Territory(7, 3, listOf(houses)))
        )

        val people = data.people()
        assertEquals(listOf(42, 3), people.map { it.address.number })
        assertEquals(listOf(1, 0), people.map { it.addressIndex })
        assertEquals(listOf(missed, first), people.first().address.history)
    }

    @Test
    fun unsuccessfulAttemptsDoNotChangeFirstConversationDefault() {
        val missed = Visit(VisitType.ATTEMPT, false, listOf("Нет дома"), at = 1)
        val first = Visit(VisitType.FIRST, true, emptyList(), at = 2)
        val repeated = Visit(VisitType.REPEAT, false, listOf("Нет дома", "Оставил письмо"), at = 3)
        val address = Address(5, visits = listOf(missed))
        assertEquals(VisitType.FIRST, address.nextType)
        val history = address.copy(visits = listOf(first, repeated, missed))
        assertEquals(VisitType.REPEAT, history.nextType)
        assertEquals(repeated, history.history.first())
        assertEquals(3, history.history.size)
    }
    @Test
    fun apartmentGroupsSortByStreetAndNumericHouseWhileRetainingOriginalIndexes() {
        val groups = listOf("ул. Мира, дом 12", "ул. Ленина, дом 14", "ул. Ленина, дом 2")
            .map { AddressGroup(it) }

        assertEquals(listOf(2, 1, 0), orderedAddressGroups(groups, AreaType.APARTMENTS).map { it.index })
        assertEquals(listOf(0, 1, 2), orderedAddressGroups(groups, AreaType.PRIVATE).map { it.index })
    }

    @Test
    fun groupSummaryCountsEachVisitedAddressOnce() {
        val visit = Visit(VisitType.ATTEMPT, false, listOf("Нет дома"))
        val group = AddressGroup("ул. Мира, дом 12",
            listOf(Address(3, visits = listOf(visit, visit)), Address(2), Address(1)))

        assertEquals("Посетили 1 из 3", group.visitProgressLabel())
        assertEquals("Без посещений", AddressGroup("ул. Ленина, дом 14").visitProgressLabel())
    }

    @Test
    fun foreignLanguageUsesLatestLanguageEvenAfterAnotherOutcome() {
        val spanish = Visit(VisitType.ATTEMPT, false, listOf("Иностранный язык"), at = 1, detail = "Испанский")
        val french = spanish.copy(at = 2, detail = "Французский")
        val letter = Visit(VisitType.ATTEMPT, false, listOf("Письмо"), at = 3, detail = "Открытка")
        val address = Address(3, visits = listOf(letter, spanish, french))

        assertEquals("Французский", address.foreignLanguage)
        assertEquals("Испанский", address.copy(visits = listOf(letter, spanish)).foreignLanguage)
        assertEquals(null, address.copy(visits = listOf(letter)).foreignLanguage)
    }

    @Test
    fun cardLanguageCanBeChangedOrHiddenWithoutEditingVisits() {
        val original = Visit(VisitType.ATTEMPT, false, listOf("Иностранный язык"), at = 1, detail = "Испанский")
        val address = Address(3, visits = listOf(original), languageOverride = "Французский")
        assertEquals("Французский", address.foreignLanguage)

        val hidden = address.copy(languageOverride = "")
        val laterAttempt = Visit(VisitType.ATTEMPT, false, listOf("Нет дома"), at = 2)
        assertEquals(null, hidden.withNewVisit(laterAttempt).foreignLanguage)
        assertEquals("Испанский", hidden.history.single().detail)
        assertEquals("Немецкий", hidden.withNewVisit(original.copy(at = 3, detail = "Немецкий")).foreignLanguage)
    }

    @Test
    fun onlyARecordedFirstConversationEnablesRepeatAndGreenBorder() {
        val first = Visit(VisitType.FIRST, true, emptyList(), at = 1)
        val quick = Visit(VisitType.ATTEMPT, false, listOf("Нет дома"), at = 2)
        val existing = Address(5, visits = listOf(first, quick))
        assertEquals(true, existing.hasFirstConversation)
        assertEquals(VisitType.REPEAT, existing.nextType)

        for (replacement in listOf(first.copy(type = VisitType.REPEAT), quick)) {
            val corrected = existing.copy(visits = listOf(replacement, quick))
            assertEquals(false, corrected.hasFirstConversation)
            assertEquals(VisitType.FIRST, corrected.nextType)
        }
    }

    @Test
    fun replacingTheOnlyFirstConversationCannotCreateARepeat() {
        val first = Visit(VisitType.FIRST, true, emptyList(), at = 1)
        val quick = Visit(VisitType.ATTEMPT, false, listOf("Нет дома"), at = 2)
        val address = Address(5, visits = listOf(first, quick))

        assertEquals(true, address.canRecordRepeat())
        assertEquals(true, address.canRecordRepeat(excludingVisitId = quick.id))
        assertEquals(false, address.canRecordRepeat(excludingVisitId = first.id))
        assertEquals(VisitType.FIRST, address.copy(visits = emptyList()).nextType)
    }
}
