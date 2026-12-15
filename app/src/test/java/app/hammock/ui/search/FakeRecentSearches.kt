package app.hammock.ui.search

import app.hammock.data.repository.RecentSearchStore
import app.hammock.data.repository.RecentSearches
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Recent searches kept in memory, for tests. */
class FakeRecentSearches : RecentSearchStore {
    val saved = MutableStateFlow<List<String>>(emptyList())

    override fun observe(): Flow<List<String>> = saved

    override suspend fun add(query: String) {
        saved.value = RecentSearches.add(saved.value, query)
    }

    override suspend fun clear() {
        saved.value = emptyList()
    }
}
