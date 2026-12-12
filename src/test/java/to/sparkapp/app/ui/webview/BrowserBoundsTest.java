package to.sparkapp.app.ui.webview;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BrowserBoundsTest {
    @Test
    void hostStillAtTheScenesFirstSizeHasNotSettled() {
        assertFalse(BrowserBounds.reachesSize(860, 700, 1946, 1154));
    }

    @Test
    void hostShorterThanExpectedHasNotSettled() {
        assertFalse(BrowserBounds.reachesSize(1946, 700, 1946, 1154));
    }

    @Test
    void hostAtItsSizeHasSettled() {
        assertTrue(BrowserBounds.reachesSize(1946, 1154, 1946, 1154));
    }

    @Test
    void roundingIntoPhysicalPixelsStillCountsAsSettled() {
        assertTrue(BrowserBounds.reachesSize(1945, 1153, 1946.4, 1154.6));
    }
}
