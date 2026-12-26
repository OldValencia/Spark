package to.sparkapp.app.windows;

import java.util.function.BooleanSupplier;

import javafx.animation.PauseTransition;
import javafx.util.Duration;
import lombok.RequiredArgsConstructor;
import to.sparkapp.app.config.AppPreferences;
import to.sparkapp.app.ui.tutorial.SparkTutorial;

/** Starts the tour a moment after the window opens, so that the window has settled first. */
@RequiredArgsConstructor
final class TutorialSchedule {
    private final SparkTutorial tutorial;
    private final AppPreferences appPreferences;
    private final BooleanSupplier windowVisible;
    private final PauseTransition delay = new PauseTransition(Duration.millis(700));

    /** Starts the tour if the user has not seen it yet. */
    void startIfPending() {
        if (!appPreferences.isTutorialPending()) {
            return;
        }

        delay.setOnFinished(event -> {
            if (windowVisible.getAsBoolean()) {
                tutorial.startIfPending();
            }
        });
        delay.playFromStart();
    }

    void replay() {
        delay.setOnFinished(event -> tutorial.start());
        delay.playFromStart();
    }

    void cancel() {
        delay.stop();
        tutorial.cancel();
    }
}
