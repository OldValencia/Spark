package to.sparkapp.app.ui.topbar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import to.sparkapp.app.config.AiConfiguration;
import to.sparkapp.app.config.TestPreferences;
import to.sparkapp.app.support.JavaFxTestRuntime;
import to.sparkapp.app.ui.webview.FxWebViewPane;
import to.sparkapp.app.windows.WindowController;

@Tag("native")
@Timeout(30)
class TopBarDragTest {
    private static final double START = 300;
    private static final double DISTANCE = 60;

    @TempDir
    Path directory;

    private Stage stage;
    private WindowController controller;
    private FxWebViewPane browser;
    private TopBarArea bar;

    @BeforeEach
    void showBar() throws Exception {
        onFx(() -> {
            var preferences = TestPreferences.at(directory.resolve("settings.json").toFile());
            stage = new Stage();
            controller = new WindowController(stage, preferences);
            browser = new FxWebViewPane("about:blank", preferences);
            bar = new TopBarArea(new AiConfiguration(preferences), browser, stage, preferences, () -> {
            }, () -> {
            }, controller, () -> {
            });
            var scene = new Scene(bar, 860, TopBarArea.HEIGHT);
            scene.getStylesheets().add(getClass().getResource("/css/shell.css").toExternalForm());
            stage.setScene(scene);
            stage.show();

            if (controller.isDocked()) {
                controller.toggleDock();
            }

            stage.setX(START);
            stage.setY(START);
        });
    }

    @AfterEach
    void closeBar() throws Exception {
        onFx(() -> {
            bar.dispose();
            controller.dispose();
            browser.shutdown(() -> {
            });
            stage.close();
        });
    }

    @Test
    void emptySpaceMovesTheWindow() throws Exception {
        onFx(() -> {
            assertEquals(DISTANCE, distanceDraggedBy(bar), 1, "The bar around its controls");
            assertEquals(DISTANCE, distanceDraggedBy(bar.lookup(".shell-drag-mark")), 1, "The drag handle");
            assertEquals(DISTANCE, distanceDraggedBy(bar.getDock().getDockContainer()), 1, "The gaps between tabs");
        });
    }

    @Test
    void controlsDoNotMoveTheWindow() throws Exception {
        onFx(() -> {
            assertEquals(0, distanceDraggedBy(bar.getSizeButton()), 1, "A button");
            assertEquals(0, distanceDraggedBy(bar.getMascot()), 1, "The mascot");
            assertEquals(0, distanceDraggedBy(bar.getDock().getDockItems().getFirst()), 1, "A tab");
        });
    }

    @Test
    void onlyADoubleClickOnEmptySpaceDocks() throws Exception {
        onFx(() -> {
            doubleClick(bar.getDock().getDockItems().getFirst());
            doubleClick(bar.getSizeButton());
            assertFalse(controller.isDocked(), "Quick clicks on controls leave the window in place");

            doubleClick(bar);
            assertTrue(controller.isDocked());
        });
    }

    private double distanceDraggedBy(Node node) {
        stage.setX(START);
        fire(node, MouseEvent.MOUSE_PRESSED, 0, 1);
        fire(node, MouseEvent.MOUSE_DRAGGED, DISTANCE, 1);
        fire(node, MouseEvent.MOUSE_RELEASED, DISTANCE, 1);

        return stage.getX() - START;
    }

    private static void doubleClick(Node node) {
        for (var count = 1; count <= 2; count++) {
            fire(node, MouseEvent.MOUSE_PRESSED, 0, count);
            fire(node, MouseEvent.MOUSE_RELEASED, 0, count);
            fire(node, MouseEvent.MOUSE_CLICKED, 0, count);
        }
    }

    private static void fire(Node node, EventType<MouseEvent> type, double moved, int clicks) {
        var held = type != MouseEvent.MOUSE_RELEASED && type != MouseEvent.MOUSE_CLICKED;
        node.fireEvent(new MouseEvent(type, 5, 5, START + 20 + moved, START + 20, MouseButton.PRIMARY, clicks,
                false, false, false, false, held, false, false, false, false, moved == 0, null));
    }

    private static void onFx(Runnable action) throws Exception {
        JavaFxTestRuntime.call(() -> {
            action.run();

            return null;
        });
    }
}
