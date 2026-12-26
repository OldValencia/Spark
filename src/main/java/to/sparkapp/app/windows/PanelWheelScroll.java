package to.sparkapp.app.windows;

import javafx.scene.control.ScrollPane;
import javafx.scene.input.ScrollEvent;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Scrolls a long panel by about as much per wheel notch as a browser page; JavaFX's own step is much shorter. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class PanelWheelScroll {
    /** JavaFX moves 40 pixels per notch, browsers about 100. */
    static final double SPEED = 3;

    static void install(ScrollPane pane) {
        pane.addEventFilter(ScrollEvent.SCROLL, event -> {
            var overflow = pane.getContent().getLayoutBounds().getHeight() - pane.getViewportBounds().getHeight();

            if (event.getDeltaY() == 0 || overflow <= 0) {
                return;
            }

            pane.setVvalue(Math.clamp(pane.getVvalue() - event.getDeltaY() * SPEED / overflow, 0.0, 1.0));
            event.consume();
        });
    }
}
