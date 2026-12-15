package com.gastosph.app.data.backup

import kotlinx.serialization.json.Json

internal object BackupJsonCodec {
    private val json: Json = Json {
        ignoreUnknownKeys = false
        encodeDefaults = true
    }

    fun encodeManifest(manifest: BackupManifest): String =
        json.encodeToString(BackupManifest.serializer(), manifest)

    fun decodeManifest(text: String): BackupManifest =
        json.decodeFromString(BackupManifest.serializer(), text)

    fun encodeData(data: BackupDataSnapshot): String =
        json.encodeToString(BackupDataSnapshot.serializer(), data)

    fun decodeData(text: String): BackupDataSnapshot =
        json.decodeFromString(BackupDataSnapshot.serializer(), text)
}
