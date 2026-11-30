package com.explainer.app.data

import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/** Request history: a JSON file in the app's internal storage, newest entries first. */
class HistoryRepository(context: Context) {

    private val file = File(context.filesDir, "history.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()
    private val loaded = CompletableDeferred<Unit>()

    private val _entries = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val entries: StateFlow<List<HistoryEntry>> = _entries.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock {
            _entries.value = runCatching {
                if (file.exists()) json.decodeFromString<List<HistoryEntry>>(file.readText()) else emptyList()
            }.getOrDefault(emptyList())
        }
        loaded.complete(Unit)
    }

    suspend fun awaitLoaded() = loaded.await()

    suspend fun upsert(entry: HistoryEntry) = mutate { list ->
        if (list.any { it.id == entry.id }) list.map { if (it.id == entry.id) entry else it }
        else listOf(entry) + list
    }

    suspend fun delete(id: String) = mutate { list -> list.filterNot { it.id == id } }

    suspend fun clear() = mutate { emptyList() }

    private suspend fun mutate(block: (List<HistoryEntry>) -> List<HistoryEntry>) = withContext(Dispatchers.IO) {
        loaded.await() // do not overwrite the file before the history is loaded
        mutex.withLock {
            val updated = block(_entries.value)
            _entries.value = updated
            val tmp = File(file.parentFile, "history.json.tmp")
            tmp.writeText(json.encodeToString(updated))
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        }
    }
}
