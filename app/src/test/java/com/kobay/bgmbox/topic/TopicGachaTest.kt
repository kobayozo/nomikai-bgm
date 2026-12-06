package com.kobay.bgmbox.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TopicGachaTest {

    @Test
    fun noRepeatUntilExhausted() {
        val genres = listOf(Topics.byId("basic")!!, Topics.byId("ifs")!!)
        val total = genres.sumOf { it.topics.size }
        val g = TopicGacha(Random(1))
        val seen = (1..total).map { g.draw(genres)!!.text }
        assertEquals(total, seen.toSet().size)
        assertEquals(0, g.remaining(genres))
        assertTrue(g.draw(genres) != null)
        assertEquals(total - 1, g.remaining(genres))
    }

    @Test
    fun topicsAreUnique() {
        val all = Topics.genres.flatMap { it.topics }
        assertEquals(all.size, all.toSet().size)
        println("topics=${all.size}")
    }
}
