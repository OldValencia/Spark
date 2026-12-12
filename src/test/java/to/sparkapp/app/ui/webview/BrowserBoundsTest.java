package to.sparkapp.app.ui.webview;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BrowserBoundsTest {
    @Test
    void sceneStillAtItsFirstSizeLagsBehindANewWindow() {
        assertFalse(BrowserBounds.sameScale(1946, 1154, 860, 700));
    }

    @Test
    void sceneWithItsNewWidthButOldHeightLagsBehind() {
        assertFalse(BrowserBounds.sameScale(1946, 1154, 1946, 700));
    }

    @Test
    void sceneThatFillsItsWindowMatches() {
        assertTrue(BrowserBounds.sameScale(1946, 1154, 1946, 1154));
    }

    @Test
    void sceneOnAScaledDisplayMatchesDespiteRounding() {
        assertTrue(BrowserBounds.sameScale(3069, 1820, 1946, 1154));
    }

    @Test
    void minimizedWindowDoesNotMatch() {
        assertFalse(BrowserBounds.sameScale(0, 0, 1946, 1154));
    }
}
