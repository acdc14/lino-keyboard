package io.github.acdc14.lino.learning

/** Learned and deleted words in memory, with the DAO's rules and order; [failing] makes every call throw as a broken database would. */
class FakeLearnedWords(vararg initial: Pair<String, Int>, private val language: String = "es") : LearnedWordsRepository {
    val rows = initial.map { (word, count) -> LearnedWord(word, language, count, 0) }.toMutableList()

    /** Deleted words: language to lowercase word (learning/R8). */
    val deleted = mutableSetOf<Pair<String, String>>()
    var failing = false

    private fun <T> call(block: () -> T): T {
        if (failing) throw IllegalStateException("database unavailable")
        return block()
    }

    private fun sorted() = rows.sortedWith(ORDER)

    override fun counts(language: String) = call { rows.filter { it.language == language }.associate { it.word to it.count } }

    override fun learn(language: String, word: String, at: Long): Int? = call {
        if (key(language, word) in deleted) return@call null
        val old = rows.firstOrNull { it.language == language && it.word == word }
        val count = (old?.count ?: 0) + 1
        rows.remove(old)
        rows += LearnedWord(word, language, count, at)
        count
    }

    private fun key(language: String, word: String) = language to DeletedWord.key(word)

    private fun remove(word: LearnedWord) = rows.removeAll { it.language == word.language && it.word == word.word }

    override fun add(language: String, word: String, uses: Int, at: Long) = call {
        val before = rows.firstOrNull { it.language == language && it.word == word }
        val stored = LearnedWord(word, language, maxOf(before?.count ?: 0, uses), at)
        rows.remove(before)
        rows += stored
        AddedWord(stored, before, deleted.remove(key(language, word)))
    }

    override fun undoAdd(added: AddedWord) = call {
        remove(added.word)
        added.before?.let { rows += it }
        if (added.wasDeleted) deleted += key(added.word.language, added.word.word)
    }

    override fun expire(cutoff: Long): Int = call {
        val old = rows.filter { it.count == 1 && it.lastUsed < cutoff }
        rows.removeAll(old)
        expiries++
        old.size
    }

    /** Times [expire] ran. */
    var expiries = 0
        private set

    override fun total() = call { rows.size }

    override fun deletedCount() = call { deleted.size }

    override fun page(after: LearnedWord?, limit: Int) = call {
        sorted().filter { after == null || ORDER.compare(it, after) > 0 }.take(limit)
    }

    override fun delete(word: LearnedWord) = call {
        remove(word)
        deleted += key(word.language, word.word)
    }

    override fun restore(word: LearnedWord) = call {
        remove(word)
        rows += word
        deleted -= key(word.language, word.word)
    }

    override fun deleteAll() = call {
        rows.clear()
        deleted.clear()
    }

    override fun words() = call { sorted().map { it.word }.distinct() }

    /** Count of [word] in the fake's language, 0 when not stored. */
    fun count(word: String) = rows.firstOrNull { it.word == word }?.count ?: 0

    private companion object {
        val ORDER = compareBy<LearnedWord>({ it.word.lowercase() }, { it.word }, { it.language })
    }
}
