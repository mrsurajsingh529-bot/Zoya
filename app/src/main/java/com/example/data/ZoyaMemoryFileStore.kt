package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Permanent on-device file persistence for Boss's important memories.
 * Stores canonical JSON records in "Zoya Memory" and a human-readable companion "Zoya Memory.txt"
 * inside app internal filesDir so memories survive app force-close, process death, and reboots.
 */
object ZoyaMemoryFileStore {

    const val MEMORY_FILE_NAME = "Zoya Memory"
    private const val MEMORY_READABLE_FILE_NAME = "Zoya Memory.txt"
    private val fileLock = Any()

    fun getMemoryFile(context: Context): File = File(context.applicationContext.filesDir, MEMORY_FILE_NAME)

    fun loadMemories(context: Context, fallback: List<MemoryFact> = emptyList()): List<MemoryFact> = synchronized(fileLock) {
        val file = getMemoryFile(context)
        val fromFile = mutableListOf<MemoryFact>()

        if (file.exists() && file.canRead()) {
            val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()?.trim().orEmpty()
            if (raw.startsWith("[")) {
                runCatching {
                    val arr = JSONArray(raw)
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val fact = o.optString("fact", "").trim()
                        if (fact.isBlank()) continue
                        val id = o.optString("id", "mf_${i}_${fact.hashCode()}").ifBlank { "mf_${i}_${fact.hashCode()}" }
                        val createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        fromFile += MemoryFact(id = id, fact = fact, createdAt = createdAt)
                    }
                }
            } else if (raw.isNotBlank()) {
                raw.lineSequence()
                    .map { it.trim().removePrefix("- ").trim() }
                    .filter { it.isNotBlank() && !it.startsWith("#") }
                    .forEachIndexed { idx, line ->
                        fromFile += MemoryFact(
                            id = "mf_txt_${idx}_${line.hashCode()}",
                            fact = line,
                            createdAt = System.currentTimeMillis()
                        )
                    }
            }
        }

        // Merge with DataStore fallback while deduplicating case-insensitively
        val merged = mutableListOf<MemoryFact>()
        val seen = HashSet<String>()
        for (item in fromFile) {
            val key = item.fact.trim().lowercase(Locale.ROOT)
            if (key.isNotBlank() && seen.add(key)) {
                merged += item.copy(fact = item.fact.trim())
            }
        }
        for (item in fallback) {
            val key = item.fact.trim().lowercase(Locale.ROOT)
            if (key.isNotBlank() && seen.add(key)) {
                merged += item.copy(fact = item.fact.trim())
            }
        }

        if (merged.isEmpty()) {
            return@synchronized ZoyaCatalogs.defaultMemories
        }

        if (!file.exists() || merged.size > fromFile.size) {
            writeMemoriesLocked(context, merged)
        }
        return@synchronized merged
    }

    fun saveMemories(context: Context, list: List<MemoryFact>) = synchronized(fileLock) {
        val deduped = mutableListOf<MemoryFact>()
        val seen = HashSet<String>()
        for (item in list) {
            val clean = item.fact.trim()
            val key = clean.lowercase(Locale.ROOT)
            if (clean.isNotBlank() && seen.add(key)) {
                deduped += item.copy(fact = clean)
            }
        }
        writeMemoriesLocked(context, deduped)
    }

    fun appendFact(context: Context, rawFact: String, fallback: List<MemoryFact> = emptyList()): List<MemoryFact> = synchronized(fileLock) {
        val clean = rawFact.trim()
        val current = loadMemories(context, fallback)
        if (clean.isBlank()) return@synchronized current
        if (current.any { it.fact.equals(clean, ignoreCase = true) }) {
            return@synchronized current
        }
        val updated = listOf(MemoryFact("m_${System.currentTimeMillis()}", clean, System.currentTimeMillis())) + current
        writeMemoriesLocked(context, updated)
        return@synchronized updated
    }

    private fun writeMemoriesLocked(context: Context, list: List<MemoryFact>) {
        val dir = context.applicationContext.filesDir
        runCatching {
            if (!dir.exists()) dir.mkdirs()
            val jsonArr = JSONArray().apply {
                list.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("fact", m.fact)
                        put("createdAt", m.createdAt)
                    })
                }
            }.toString(2)

            val primaryFile = File(dir, MEMORY_FILE_NAME)
            val tmpFile = File(dir, "$MEMORY_FILE_NAME.tmp")
            tmpFile.writeText(jsonArr, Charsets.UTF_8)
            if (!tmpFile.renameTo(primaryFile)) {
                primaryFile.writeText(jsonArr, Charsets.UTF_8)
                tmpFile.delete()
            }

            // Human-readable companion copy
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val txtBuilder = StringBuilder().apply {
                append("# Zoya Memory — Permanent Boss Memory File\n")
                list.forEach { m ->
                    val ts = fmt.format(Date(if (m.createdAt > 0L) m.createdAt else System.currentTimeMillis()))
                    append("- [").append(ts).append("] ").append(m.fact).append('\n')
                }
            }
            File(dir, MEMORY_READABLE_FILE_NAME).writeText(txtBuilder.toString(), Charsets.UTF_8)
        }
    }
}
