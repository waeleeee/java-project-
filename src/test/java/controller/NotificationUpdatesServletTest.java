package controller;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NotificationUpdatesServletTest {
    @Test
    void quoteJsonEscapesQuotesAndBackslashes() {
        assertEquals("\"a\\\"b\\\\c\"", NotificationUpdatesServlet.quoteJson("a\"b\\c"));
    }

    @Test
    void quoteJsonEscapesLineBreaksAndControlCharacters() {
        assertEquals("\"line\\nbreak\\u0001\"",
                NotificationUpdatesServlet.quoteJson("line\nbreak" + (char) 1));
    }

    @Test
    void quoteJsonRepresentsNullAsJsonNull() {
        assertEquals("null", NotificationUpdatesServlet.quoteJson(null));
    }

    @Test
    void quoteJsonPreservesInternalTargetPath() {
        assertEquals("\"/requests/view?id=12\"",
                NotificationUpdatesServlet.quoteJson("/requests/view?id=12"));
    }
}
