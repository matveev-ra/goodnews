package com.ramzez.goodnews

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.StringWriter

class TerritoryBackupTest {
    private val sample = TerritoryData(
        zones = listOf(Zone(2, AreaType.APARTMENTS, 50), Zone(7, AreaType.PRIVATE, 20)),
        territories = listOf(
            Territory(2, 5, listOf(AddressGroup("ул. Мира, дом 12", listOf(
                Address(
                    42,
                    name = "Анна",
                    visits = listOf(
                        Visit(VisitType.FIRST, true, emptyList(), notes = "Первая беседа", at = 100),
                        Visit(VisitType.ATTEMPT, false, listOf("Домофон"), at = 200, detail = "Попросили перезвонить")
                    ),
                    languageOverride = "Французский",
                    personOverride = PersonDetails(Interlocutor.WOMAN, age = 39),
                    addedManually = true
                )
            )))),
            Territory(7, 3, listOf(AddressGroup("Лесная", listOf(Address(3)))))
        ),
        apartmentStep = 100,
        privateStep = 30
    )

    @Test
    fun roundTripKeepsAddressesHistoryAndStepSettings() {
        val restored = TerritoryBackup.read(encode().reader())
        assertEquals(sample, restored)
        assertEquals(listOf(100, 50), restored.apartmentSteps)
    }

    @Test
    fun restoresBothApartmentChoicesAndThePrivateStep() {
        val configured = sample.copy(apartmentStep = 45, secondApartmentStep = 90, privateStep = 24)
        val restored = TerritoryBackup.read(encode(configured).reader())
        assertEquals(listOf(45, 90), restored.apartmentSteps)
        assertEquals(24, restored.privateStep)
        assertThrows(InvalidTerritoryBackup::class.java) {
            TerritoryBackup.read(encode(configured.copy(secondApartmentStep = 45)).reader())
        }
        assertEquals(listOf(50, 100), TerritoryData().apartmentSteps)
    }

    @Test
    fun rejectsWrongVersionAndMissingRequiredData() {
        val copy = encode()
        assertThrows(InvalidTerritoryBackup::class.java) {
            TerritoryBackup.read(copy.replace("\"version\":1", "\"version\":2").reader())
        }
        assertThrows(InvalidTerritoryBackup::class.java) {
            TerritoryBackup.read(copy.replace("\"name\":\"Анна\",", "").reader())
        }
        assertThrows(InvalidTerritoryBackup::class.java) {
            TerritoryBackup.read(copy.replace("\"zoneNumber\":2", "\"zoneNumber\":99").reader())
        }
    }

    @Test
    fun customStepSurvivesRestoreAndAllowsAStartAboveTheStep() {
        val custom = sample.copy(
            zones = listOf(Zone(8, AreaType.PRIVATE, 1, customStep = true)),
            territories = listOf(Territory(8, 27), Territory(8, 40))
        )
        val copy = encode(custom)
        assertEquals(custom, TerritoryBackup.read(copy.reader()))
        assertThrows(InvalidTerritoryBackup::class.java) {
            TerritoryBackup.read(copy.replace(",\"customStep\":true", "").reader())
        }
        assertThrows(InvalidTerritoryBackup::class.java) {
            TerritoryBackup.read(copy.replace("\"start\":27", "\"start\":0").reader())
        }
    }

    @Test
    fun ignoresZoneRecordsWithNoTerritoriesFromAnOlderBackup() {
        val oldData = sample.copy(zones = sample.zones + Zone(91, AreaType.PRIVATE, 20))
        assertEquals(sample, TerritoryBackup.read(encode(oldData).reader()))
    }

    private fun encode(data: TerritoryData = sample): String =
        StringWriter().apply { TerritoryBackup.write(data, this) }.toString()
}
