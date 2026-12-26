package to.sparkapp.app.windows;

import static org.junit.jupiter.api.Assertions.assertEquals;

import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.ScrollEvent.HorizontalTextScrollUnits;
import javafx.scene.input.ScrollEvent.VerticalTextScrollUnits;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import to.sparkapp.app.support.JavaFxTestRuntime;

@Tag("native")
@Timeout(20)
class PanelWheelScrollTest {
    private static final double NOTCH = 40;

    @Test
    void aWheelNotchMovesThePanelFurtherThanJavaFxWould() throws Exception {
        JavaFxTestRuntime.call(() -> {
            var pane = panel(2000);

            turnWheel(pane, -NOTCH);
            assertEquals(NOTCH * PanelWheelScroll.SPEED, offset(pane), 1);

            turnWheel(pane, NOTCH);
            assertEquals(0, offset(pane), 1);

            turnWheel(pane, -5000);
            assertEquals(1, pane.getVvalue(), 0.001, "The panel stops at its end");

            return null;
        });
    }

    @Test
    void aPanelThatFitsStaysInPlace() throws Exception {
        JavaFxTestRuntime.call(() -> {
            var pane = panel(100);

            turnWheel(pane, -NOTCH);
            assertEquals(0, pane.getVvalue(), 0.001);

            return null;
        });
    }

    private static ScrollPane panel(double contentHeight) {
        var content = new Region();
        content.setMinHeight(contentHeight);
        content.setPrefSize(200, contentHeight);

        var pane = new ScrollPane(content);
        PanelWheelScroll.install(pane);
        new Scene(pane, 300, 400);
        pane.applyCss();
        pane.layout();

        return pane;
    }

    private static double offset(ScrollPane pane) {
        return pane.getVvalue() * (pane.getContent().getLayoutBounds().getHeight() - pane.getViewportBounds().getHeight());
    }

    private static void turnWheel(ScrollPane pane, double delta) {
        pane.getContent().fireEvent(new ScrollEvent(ScrollEvent.SCROLL, 10, 10, 10, 10, false, false, false, false, false,
                false, 0, delta, 0, delta, HorizontalTextScrollUnits.NONE, 0, VerticalTextScrollUnits.NONE, 0, 0, null));
    }
}
