package com.kobay.bgmbox.music

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MusicEngineTest {

    @Test
    fun finishedLoopsExistForEveryStyle() {
        val root = File("src/main/assets/bgm")
        assertTrue("bgm folder missing", root.isDirectory)
        for (style in Styles.all) {
            val f = File(root, "${style.id}.ogg")
            assertTrue("${style.id}.ogg missing", f.isFile && f.length() > 20_000)
        }
        val meta = File(root, "tracks.json")
        assertTrue("tracks.json missing", meta.isFile)
    }
}
