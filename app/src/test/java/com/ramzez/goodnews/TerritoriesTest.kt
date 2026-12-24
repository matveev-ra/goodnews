package com.ramzez.goodnews

import org.junit.Assert.assertEquals
import org.junit.Test

class TerritoriesTest {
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
}
