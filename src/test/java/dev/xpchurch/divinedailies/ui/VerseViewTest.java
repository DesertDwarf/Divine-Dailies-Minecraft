package dev.xpchurch.divinedailies.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VerseViewTest {
    @Test
    void chunksAtSpacesWithinTheLimit() {
        List<String> chunks = VerseView.chunk("aaa bbb ccc ddd", 7);
        assertEquals(List.of("aaa bbb", "ccc ddd"), chunks);
        assertEquals(List.of(""), VerseView.chunk("", 10));
        assertEquals(List.of("short"), VerseView.chunk("short", 190));
        for (String chunk : VerseView.chunk("word ".repeat(200).strip(), 190)) assertTrue(chunk.length() <= 190);
    }
}
