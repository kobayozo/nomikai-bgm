package com.kobay.bgmbox.topic

import kotlin.random.Random

class Topic(val genre: Genre, val text: String)

/** 選ばれたジャンルから、出尽くすまで同じお題を出さないように引く。 */
class TopicGacha(private val rnd: Random = Random.Default) {
    private val drawn = HashSet<String>()

    fun draw(genres: Collection<Genre>): Topic? {
        val all = genres.flatMap { g -> g.topics.map { Topic(g, it) } }
        if (all.isEmpty()) return null
        var pool = all.filter { it.text !in drawn }
        if (pool.isEmpty()) {
            all.forEach { drawn -= it.text }
            pool = all
        }
        val t = pool.random(rnd)
        drawn += t.text
        return t
    }

    /** 演出用。重複管理に影響しない。 */
    fun peek(genres: Collection<Genre>): Topic? {
        val g = genres.filter { it.topics.isNotEmpty() }.randomOrNull(rnd) ?: return null
        return Topic(g, g.topics.random(rnd))
    }

    fun remaining(genres: Collection<Genre>): Int =
        genres.sumOf { g -> g.topics.count { it !in drawn } }
}
