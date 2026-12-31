package com.brahmadeo.supertonic.tts.read

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class MyStoryTest {
    private val dir = listOf("src/main/assets/read", "app/src/main/assets/read").map { File(it) }.first { it.isDirectory }
    private val words by lazy { File(dir, "ranks.txt").bufferedReader().useLines { Words(it) } }
    private val long = "Tom looked at the old door and waited. It was cold, and there was nobody in the street. \"Hello?\" he said. The door opened a little, and a small cat came out. It looked at Tom and sat down. \"You are late,\" said the cat. Tom did not know what to say. "
    private val said = """Sure! Here is your story:
```
Title: The Late Cat
Ru: Кот, который опоздал
About: Том ждёт у двери, а выходит кот.

## Episode 1: The Door
**$long**

$long
?What came out of the door? | A small cat | An old man | A big dog
>The cat has a letter for Tom.
~nobody: никто; late: поздно

### The Letter
$long

$long
? Who is late? | It is Tom | It is the cat | It is the dog
> The end.
~ street: улица
```"""

    /** Models dress the answer up: what they add is taken off, the form stays. */
    @Test fun cleaned() {
        val t = MyStory.clean(said); assertTrue(t.startsWith("title: The Late Cat")); assertFalse("```" in t || "**" in t)
        val x = MyStory.look(words, t, 1600, listOf("letter", "street", "whale"))!!; assertEquals(2, x.story.size); assertEquals("The Door", x.story.episodes[0].title); assertEquals("The Letter", x.story.episodes[1].title)
        assertEquals("A small cat", x.story.episodes[0].question!!.right); assertEquals("The cat has a letter for Tom.", x.story.episodes[0].hook); assertEquals("никто", x.story.episodes[0].gloss["nobody"])
        assertTrue("${x.share} ${x.hard}", x.share > 0.95f); assertEquals(1, x.met)
        assertNull(MyStory.look(words, "I cannot write this story.", 1600, emptyList())); assertNull(MyStory.look(words, t.substringBefore("# The Letter"), 1600, emptyList()))
    }
    @Test fun hardIsSeen() { val x = MyStory.look(words, MyStory.clean(said.replace("waited", "vacillated").replace("old", "dilapidated")), 1100, emptyList())!!; assertTrue(x.hard.toString(), "vacillate" in x.hard || "vacillated" in x.hard); assertTrue("dilapidated" in x.hard) }
    @Test fun asked() { val p = MyStory.prompt(MyStory.THEMES[0], "про кота", "A2", listOf("reluctant", "gaze"), 3); assertTrue("reluctant, gaze" in p && "про кота" in p && "exactly 3 episodes" in p && "CEFR A2" in p) }
}
