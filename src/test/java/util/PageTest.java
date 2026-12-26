package util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class PageTest {
    @Test
    void splitsItemsIntoPages() {
        List<Integer> items = java.util.stream.IntStream.rangeClosed(1, 25).boxed().toList();

        Page<Integer> second = Page.of(items, "2", 10);

        assertEquals(2, second.getPageNumber());
        assertEquals(3, second.getTotalPages());
        assertEquals(25, second.getTotalItems());
        assertEquals(List.of(11, 12, 13, 14, 15, 16, 17, 18, 19, 20), second.getItems());
    }

    @Test
    void clampsPagesPastTheEndAndKeepsEmptyListsValid() {
        Page<Integer> pastEnd = Page.of(List.of(1, 2), "9", 10);
        Page<Integer> empty = Page.of(List.of(), null, 10);

        assertEquals(1, pastEnd.getPageNumber());
        assertEquals(List.of(1, 2), pastEnd.getItems());
        assertEquals(1, empty.getTotalPages());
        assertEquals(0, empty.getTotalItems());
    }

    @Test
    void rejectsMalformedPageNumbers() {
        assertThrows(IllegalArgumentException.class, () -> Page.of(List.of(1), "zero", 10));
        assertThrows(IllegalArgumentException.class, () -> Page.of(List.of(1), "0", 10));
    }
}
