package to.sparkapp.app.browser;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import to.sparkapp.app.config.AppPreferences;
import to.sparkapp.app.config.TestPreferences;

class BrowserPresentationMemoryTest {
    @TempDir
    Path directory;

    @Test
    void quickHideKeepsThePageReadyAndALongOneGivesMemoryBack() throws Exception {
        var presentation = new BrowserPresentation(preferences(true), Duration.ofMillis(300));

        presentation.hibernate();
        assertFalse(presentation.wantsLowMemory(), "A page hidden a moment ago must stay ready to show");

        Thread.sleep(400);
        assertTrue(presentation.wantsLowMemory());

        presentation.wakeup(0, true);
        assertFalse(presentation.wantsLowMemory(), "A shown page always uses normal memory");
    }

    @Test
    void withTheSettingOffMemoryIsNeverReduced() throws Exception {
        var presentation = new BrowserPresentation(preferences(false), Duration.ZERO);

        presentation.hibernate();
        Thread.sleep(50);

        assertFalse(presentation.wantsLowMemory());
    }

    @Test
    void hidingAgainRestartsTheWait() throws Exception {
        var presentation = new BrowserPresentation(preferences(true), Duration.ofMillis(300));

        presentation.hibernate();
        Thread.sleep(200);
        presentation.wakeup(0, true);
        presentation.hibernate();
        Thread.sleep(200);

        assertFalse(presentation.wantsLowMemory(), "Time hidden before the last show does not count");
    }

    @Test
    void aHiddenPageStaysAwakeForAWhileAndThenSleeps() throws Exception {
        var presentation = new BrowserPresentation(preferences(false), Duration.ofMillis(300));
        presentation.wakeup(0, true);
        assertTrue(presentation.isAwake());

        presentation.hibernate();
        assertTrue(presentation.isAwake(), "A page hidden a moment ago must not see itself hidden");

        Thread.sleep(400);
        assertFalse(presentation.isAwake(), "A page sleeps even when memory is not reduced");

        presentation.wakeup(0, true);
        assertTrue(presentation.isAwake());
    }

    @Test
    void aSiteSetToSleepAtOnceSleepsWhenHiddenButKeepsItsMemoryForAWhile() throws Exception {
        var presentation = new BrowserPresentation(preferences(true), Duration.ofMillis(300));
        presentation.setAwakeInBackground(false);
        presentation.wakeup(0, true);
        assertTrue(presentation.isAwake(), "A shown page is always awake");

        presentation.hibernate();
        assertFalse(presentation.isAwake());
        assertFalse(presentation.wantsLowMemory(), "A quick hide and show must not make the page redraw");

        Thread.sleep(400);
        assertTrue(presentation.wantsLowMemory());
    }

    @Test
    void aPageNotReadyToShowIsNotAwake() {
        var presentation = new BrowserPresentation(preferences(true), Duration.ofMinutes(1));
        presentation.wakeup(0, false);

        assertFalse(presentation.isAwake());
    }

    private AppPreferences preferences(boolean reduce) {
        var preferences = TestPreferences.at(directory.resolve("settings.json").toFile());
        preferences.setBackgroundMemoryReductionEnabled(reduce);

        return preferences;
    }
}
