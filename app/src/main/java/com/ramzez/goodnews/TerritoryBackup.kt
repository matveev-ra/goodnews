package com.ramzez.goodnews

import com.google.gson.Gson
import com.google.gson.JsonObject
import java.io.Reader
import java.io.Writer
import java.util.Objects

internal object TerritoryBackup {
    private const val Format = "goodnews-territories"
    private const val Version = 1
    private const val MaxCharacters = 16 * 1024 * 1024
    private val gson = Gson()

    fun write(data: TerritoryData, output: Writer) {
        val document = JsonObject().apply {
            addProperty("format", Format)
            addProperty("version", Version)
            add("data", gson.toJsonTree(data))
        }
        val text = gson.toJson(document)
        require(text.length <= MaxCharacters) { "Резервная копия слишком большая." }
        output.write(text)
    }

    fun read(input: Reader): TerritoryData {
        val text = StringBuilder()
        val buffer = CharArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (text.length + count > MaxCharacters) {
                throw InvalidTerritoryBackup("Файл резервной копии слишком большой.")
            }
            text.append(buffer, 0, count)
        }

        val document = gson.fromJson(text.toString(), JsonObject::class.java)
        if (document?.get("format") != gson.toJsonTree(Format)) {
            throw InvalidTerritoryBackup("Выберите резервную копию Good News.")
        }
        if (document.get("version") != gson.toJsonTree(Version)) {
            throw InvalidTerritoryBackup("Эта версия резервной копии не поддерживается.")
        }
        val payload = document.getAsJsonObject("data")
        val data = gson.fromJson(payload, TerritoryData::class.java)
        // Gson can construct Kotlin models with missing required fields. Only accept the full v1 shape.
        if (data == null || gson.toJsonTree(data) != payload || !data.hasValidAddressStructure()) {
            throw InvalidTerritoryBackup("Данные резервной копии повреждены.")
        }
        return data.withoutUnusedZones()
    }

    private fun TerritoryData.hasValidAddressStructure(): Boolean {
        val (firstApartmentStep, secondApartmentStep) = apartmentSteps
        if (firstApartmentStep <= 0 || secondApartmentStep <= 0 ||
            firstApartmentStep == secondApartmentStep || privateStep <= 0
        ) return false
        val zonesByNumber = zones.associateBy { it.number }
        if (zonesByNumber.size != zones.size ||
            zones.any { it.number <= 0 || it.step <= 0 || !Objects.nonNull(it.type) }
        ) return false
        if (territories.distinctBy { it.zoneNumber to it.start }.size != territories.size) return false

        return territories.all { territory ->
            val zone = zonesByNumber[territory.zoneNumber] ?: return@all false
            allowsTerritoryStart(territory.start, zone.step, zone.customStep == true) && territory.groups.all { group ->
                Objects.nonNull(group.label) &&
                    group.addresses.distinctBy { it.number }.size == group.addresses.size &&
                    group.addresses.all { address ->
                        address.number > 0 && Objects.nonNull(address.name) &&
                            address.visits.distinctBy { it.id }.size == address.visits.size &&
                            address.visits.all { visit ->
                                Objects.nonNull(visit.type) && Objects.nonNull(visit.notes) &&
                                    Objects.nonNull(visit.id) && visit.id.isNotBlank() &&
                                    visit.marks.all(Objects::nonNull)
                            }
                    }
            }
        }
    }
}

internal class InvalidTerritoryBackup(message: String) : IllegalArgumentException(message)
