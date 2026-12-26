package com.example.connectionsbuddy.data

import androidx.datastore.core.Serializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

class CalibrationDataSerializer(private val json: Json = AppJson) : Serializer<CalibrationData> {
    override val defaultValue: CalibrationData
        get() = CalibrationData()

    override suspend fun readFrom(input: InputStream): CalibrationData {
        return try {
            val raw = input.bufferedReader().use { it.readText() }
            json.decodeFromString(CalibrationData.serializer(), raw)
        } catch (_: Exception) {
            defaultValue
        }
    }

    override suspend fun writeTo(t: CalibrationData, output: OutputStream) {
        withContext(Dispatchers.IO) {
            val raw = json.encodeToString(CalibrationData.serializer(), t)
            output.write(raw.toByteArray())
        }
    }
}
