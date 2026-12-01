package com.zxn.wallet.ai.suggest

import com.zxn.wallet.data.local.dao.CategoryDao
import com.zxn.wallet.data.local.dao.TransactionDao
import com.zxn.wallet.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Suggestion(val categoryId: Long, val probability: Double)

/**
 * Personalised, fully on-device category suggestions. Learns from every transaction the user has
 * categorised (so corrections improve it automatically) and falls back to seed keywords for new users.
 */
@Singleton
class CategorySuggester @Inject constructor(
    private val txDao: TransactionDao,
    private val categoryDao: CategoryDao,
) {
    private class Snapshot(val signature: String, val builtAt: Long, val models: Map<TransactionType, NaiveBayesText<Long>>)

    private var snapshot: Snapshot? = null
    private val mutex = Mutex()

    suspend fun suggest(note: String, type: TransactionType, limit: Int = 2): List<Suggestion> {
        if (type == TransactionType.TRANSFER || note.trim().length < 3) return emptyList()
        val model = current().models[type] ?: return emptyList()
        return model.predict(note, limit, minProbability = 0.3).map { Suggestion(it.first, it.second) }
    }

    private suspend fun current(): Snapshot = mutex.withLock {
        val signature = "${txDao.count()}:${txDao.maxId()}"
        val now = System.currentTimeMillis()
        val s = snapshot
        // Rebuild when data changed, or every 20 s (cheap) so category edits/corrections are picked up.
        if (s != null && s.signature == signature && now - s.builtAt < 20_000) return s
        build(signature, now).also { snapshot = it }
    }

    private suspend fun build(signature: String, now: Long): Snapshot {
        val categories = categoryDao.getAllActive()
        val activeIds = categories.map { it.id }.toSet()
        val models = TransactionType.entries.associateWith { NaiveBayesText<Long>() }
        // Seeds (weak): built-in categories identified by their stable defaultKey.
        for (c in categories) {
            val words = c.defaultKey?.let { SeedKeywords.byKey[it] } ?: continue
            val m = models.getValue(c.type)
            words.forEach { m.add(it, c.id, weight = 0.6) }
        }
        // The user's own history (strong).
        for (row in txDao.trainingRows(3000)) {
            if (row.categoryId in activeIds) models.getValue(row.type).add(row.note, row.categoryId, 1.0)
        }
        return Snapshot(signature, now, models)
    }
}
