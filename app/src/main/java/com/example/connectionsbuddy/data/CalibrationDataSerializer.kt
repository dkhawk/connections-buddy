package com.example.connectionsbuddy.data

import androidx.datastore.core.Serializer
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream

class CalibrationDataSerializer(private val moshi: Moshi) : Serializer<CalibrationData> {
    override val defaultValue: CalibrationData
        get() = CalibrationData()

    override suspend fun readFrom(input: InputStream): CalibrationData {
        return try {
            val json = input.bufferedReader().use { it.readText() }
            moshi.adapter(CalibrationData::class.java).fromJson(json) ?: defaultValue
        } catch (e: Exception) {
            defaultValue
        }
    }

    override suspend fun writeTo(t: CalibrationData, output: OutputStream) {
        withContext(Dispatchers.IO) {
            val json = moshi.adapter(CalibrationData::class.java).toJson(t)
            output.write(json.toByteArray())
        }
    }
}
