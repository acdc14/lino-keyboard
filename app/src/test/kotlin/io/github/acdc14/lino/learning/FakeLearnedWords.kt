package io.github.acdc14.lino.learning

/** Learned words in memory, sorted like the DAO; [failing] makes every call throw as a broken database would. */
class FakeLearnedWords(vararg initial: Pair<String, Int>, private val language: String = "es") : LearnedWordsRepository {
    val rows = initial.map { (word, count) -> LearnedWord(word, language, count, 0) }.toMutableList()
    var failing = false

    private fun <T> call(block: () -> T): T {
        if (failing) throw IllegalStateException("database unavailable")
        return block()
    }

    private fun sorted() = rows.sortedWith(ORDER)

    override fun counts(language: String) = call { rows.filter { it.language == language }.associate { it.word to it.count } }

    override fun learn(language: String, word: String, at: Long): Int = call {
        val old = rows.firstOrNull { it.language == language && it.word == word }
        val count = (old?.count ?: 0) + 1
        rows.remove(old)
        rows += LearnedWord(word, language, count, at)
        count
    }

    override fun find(language: String, word: String) = call { rows.firstOrNull { it.language == language && it.word == word } }

    override fun put(word: LearnedWord) = call {
        rows.removeAll { it.language == word.language && it.word == word.word }
        rows += word
    }.let { }

    override fun remove(language: String, word: String) = call { rows.removeAll { it.language == language && it.word == word } }.let { }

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

    override fun page(after: LearnedWord?, limit: Int) = call {
        sorted().filter { after == null || ORDER.compare(it, after) > 0 }.take(limit)
    }

    override fun delete(word: LearnedWord) = call { rows.removeAll { it.word == word.word && it.language == word.language } }.let { }

    override fun restore(word: LearnedWord) = call { rows += word }

    override fun deleteAll() = call { rows.clear() }

    override fun words() = call { sorted().map { it.word }.distinct() }

    /** Count of [word] in the fake's language, 0 when not stored. */
    fun count(word: String) = rows.firstOrNull { it.word == word }?.count ?: 0

    private companion object {
        val ORDER = compareBy<LearnedWord>({ it.word.lowercase() }, { it.word }, { it.language })
    }
}
