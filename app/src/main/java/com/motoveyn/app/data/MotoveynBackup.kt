package com.motoveyn.app.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

internal class MotoveynBackup(private val context: Context) {
    private companion object {
        val EXT_REGEX = Regex("[A-Za-z0-9]{1,10}")
    }
    private val main = "motoveyn_store_v1"
    private val stores = listOf(main, "motoveyn_ble", "ride_diagnostics", "motoveyn_reminder_throttle")
        .associateWith { context.getSharedPreferences(it, Context.MODE_PRIVATE) }
    private val resolver = context.contentResolver
    private val authority = "${context.packageName}.fileprovider"

    class MissingDocument(val title: String) : Exception()

    // JSON alone cannot distinguish Int, Long and Float across a round trip.
    private fun encode(values: Map<String, *>): JSONObject = JSONObject().apply {
        for ((key, value) in values) {
            val type = when (value) {
                is Boolean -> "bool"
                is String -> "string"
                is Int -> "int"
                is Long -> "long"
                is Float -> "float"
                else -> error("Unsupported preference")
            }
            put(key, JSONArray().put(type).put(value))
        }
    }

    private fun decode(json: JSONObject): MutableMap<String, Any> =
        json.keys().asSequence().associateWith { key ->
            val pair = json.getJSONArray(key)
            when (pair.getString(0)) {
                "bool" -> pair.getBoolean(1)
                "string" -> pair.getString(1)
                "int" -> pair.getInt(1)
                "long" -> pair.getLong(1)
                "float" -> pair.getDouble(1).toFloat().also { require(it.isFinite()) }
                else -> error("Unknown preference type")
            }
        }.toMutableMap()

    private fun replace(store: SharedPreferences, values: Map<String, *>) {
        val editor = store.edit().clear()
        for ((key, value) in values) when (value) {
            is Boolean -> editor.putBoolean(key, value)
            is String -> editor.putString(key, value)
            is Int -> editor.putInt(key, value)
            is Long -> editor.putLong(key, value)
            is Float -> editor.putFloat(key, value)
            else -> error("Unsupported preference")
        }
        check(editor.commit())
    }

    fun export(output: OutputStream, password: String) {
        RideDiagnostics.flush(context)
        val manifest = JSONObject().put("version", 3)
        val snapshot = stores.getValue(main).all.toMutableMap()
        val docs = JSONArray(snapshot["vault_json"] as? String ?: "[]")
        val files = (0 until docs.length()).map { index ->
            val doc = docs.getJSONObject(index)
            val uri = Uri.parse(doc.getString("uriString"))
            val missing = MissingDocument(doc.getString("title"))
            if (uri.scheme != "content") throw missing
            val mime = runCatching { resolver.getType(uri) }.getOrNull()
            doc.put("mime", mime ?: "application/octet-stream")
            doc.remove("uriString")
            val open: () -> InputStream = {
                try {
                    resolver.openInputStream(uri) ?: throw missing
                } catch (_: Exception) {
                    throw missing
                }
            }
            open
        }
        snapshot["vault_json"] = docs.toString()
        for ((name, store) in stores) manifest.put(name, encode(if (name == main) snapshot else store.all))
        BackupStream.write(output, password, manifest.toString().toByteArray(), files)
    }

    /** Returns true for legacy backups, which only carry file links. */
    fun restore(input: InputStream, password: String, canApply: () -> Boolean = { true }): Boolean {
        val dir = File(context.filesDir, "vault/${UUID.randomUUID()}")
        var applied = false
        try {
            lateinit var restored: Map<String, MutableMap<String, Any>>
            val legacy = BackupStream.read(input, password) { bytes ->
                val manifest = JSONObject(String(bytes, Charsets.UTF_8))
                require(manifest.getInt("version") == 3)
                restored = stores.keys.associateWith { decode(manifest.getJSONObject(it)) }
                val values = restored.getValue(main)
                val docs = JSONArray(values.getValue("vault_json") as String)
                if (docs.length() > 0) check(dir.mkdirs())
                val outputs = (0 until docs.length()).map { index ->
                    val doc = docs.getJSONObject(index)
                    doc.getString("id")
                    doc.getString("title")
                    doc.getString("subtitle")
                    val mime = doc.optString("mime")
                    val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                        ?.takeIf { EXT_REGEX.matches(it) } ?: "bin"
                    val target = File(dir, "$index.$ext")
                    val uri = FileProvider.getUriForFile(context, authority, target)
                    doc.put("uriString", uri.toString())
                    val open: () -> OutputStream = { target.outputStream().buffered() }
                    open
                }
                values["vault_json"] = docs.toString()
                outputs
            }
            check(canApply())
            if (legacy != null) {
                check(MotoveynRepository(context).importAllFromJson(String(legacy, Charsets.UTF_8)))
                return true
            }
            // No settings change until the last document and end of archive have authenticated.
            val before = stores.mapValues { it.value.all }
            try {
                for (name in stores.keys.reversed()) replace(stores.getValue(name), restored.getValue(name))
                applied = true
            } catch (failure: Exception) {
                for ((name, store) in stores) runCatching { replace(store, before.getValue(name)) }
                throw failure
            }
            return false
        } finally {
            if (!applied) dir.deleteRecursively()
        }
    }
}
