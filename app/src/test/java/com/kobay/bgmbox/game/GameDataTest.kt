package com.kobay.bgmbox.game

import com.kobay.bgmbox.trivia.Trivia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameDataTest {

    @Test
    fun ishinTopicsAreUnique() {
        val all = IshinTopics.genres.flatMap { it.topics }
        assertEquals(all.size, all.toSet().size)
        assertEquals(IshinTopics.genres.size, IshinTopics.genres.map { it.id }.toSet().size)
    }

    @Test
    fun triviaEntriesAreUnique() {
        assertEquals(Trivia.entries.size, Trivia.entries.map { it.id }.toSet().size)
        assertTrue(Trivia.entries.isNotEmpty())
        assertTrue(Trivia.genres.isNotEmpty())
        for (e in Trivia.entries) {
            assertTrue(e.id, e.general.isNotBlank())
            assertTrue(e.id, Trivia.genre(e.genreId) != null)
        }
    }

    @Test
    fun puzzlesAreWellFormed() {
        assertEquals(Puzzles.all.size, Puzzles.all.map { it.id }.toSet().size)
        for (p in Puzzles.all) {
            assertTrue(p.id, p.level in 1..3)
            assertTrue(p.id, p.hints.size == 3)
            assertTrue(p.id, p.question.endsWith("？"))
            assertTrue(p.id, p.answer.isNotBlank())
        }
    }
}
