package to.sparkapp.app.ui.topbar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import javafx.scene.Scene;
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
class TopBarTabsWidthTest {
    private static final double OLD_LIMIT = 500;

    @TempDir
    Path directory;

    private Stage stage;
    private WindowController controller;
    private FxWebViewPane browser;
    private TopBarArea bar;

    @BeforeEach
    void showBar() throws Exception {
        JavaFxTestRuntime.call(() -> {
            var preferences = TestPreferences.at(directory.resolve("settings.json").toFile());
            stage = new Stage();
            controller = new WindowController(stage, preferences);
            browser = new FxWebViewPane("about:blank", preferences);
            bar = new TopBarArea(new AiConfiguration(preferences), browser, stage, preferences, () -> {
            }, () -> {
            }, controller, () -> {
            });
            stage.setX(-20000);
            stage.setY(-20000);
            var scene = new Scene(bar, 700, TopBarArea.HEIGHT);
            scene.getStylesheets().add(getClass().getResource("/css/shell.css").toExternalForm());
            stage.setScene(scene);
            stage.show();

            return null;
        });
    }

    @AfterEach
    void closeBar() throws Exception {
        JavaFxTestRuntime.call(() -> {
            bar.dispose();
            controller.dispose();
            browser.shutdown(() -> {
            });
            stage.close();

            return null;
        });
    }

    @Test
    void aWideWindowShowsEveryTabWithoutScrolling() throws Exception {
        resizeTo(allTabsWidth() + 400);

        JavaFxTestRuntime.call(() -> {
            var dock = bar.getDock();
            var visible = dock.getScrollPane().getViewportBounds().getWidth();

            assertTrue(dock.getDockContainer().getWidth() > OLD_LIMIT, "The test needs more tabs than used to fit");
            assertTrue(visible >= dock.getDockContainer().getWidth() - 1, "Every tab is in view: " + visible);
            assertTrue(dock.lookupAll(".dock-scroll-arrow").stream().noneMatch(arrow -> arrow.isVisible()),
                    "Nothing is left to scroll to");

            return null;
        });
    }

    @Test
    void tabsTakeTheRoomAWiderWindowGives() throws Exception {
        // The drag handle's extra room is complete from 800, so every further pixel belongs to the tabs.
        resizeTo(800);
        var before = dockWidth();

        resizeTo(850);

        assertEquals(before + 50, dockWidth(), 1);
    }

    private double allTabsWidth() throws Exception {
        return JavaFxTestRuntime.call(() -> bar.getDock().desiredWidth(stage.getOutputScaleX()));
    }

    private double dockWidth() throws Exception {
        return JavaFxTestRuntime.call(() -> bar.getDock().getWidth());
    }

    private void resizeTo(double width) throws Exception {
        JavaFxTestRuntime.call(() -> {
            stage.setWidth(width);

            return null;
        });
        Thread.sleep(400);
    }
}
