package to.sparkapp.app.windows;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.TimeUnit;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import to.sparkapp.app.config.AiConfiguration;
import to.sparkapp.app.config.AppPreferences;
import to.sparkapp.app.support.JavaFxTestRuntime;
import to.sparkapp.app.support.OtherAppWindows;
import to.sparkapp.app.utils.NativeWindowUtils;

/**
 * Hiding Spark must leave the windows under it as they were. Raising another window covers the one in use, which looks
 * as if that window was hidden together with Spark.
 */
@Tag("native")
@Timeout(60)
class HideKeepsWindowOrderTest {
    private OtherAppWindows apps;
    private MainWindow spark;

    @BeforeEach
    void openWindows() throws Exception {
        apps = new OtherAppWindows();
        spark = JavaFxTestRuntime.call(() -> {
            var preferences = new AppPreferences();
            var window = new MainWindow(new AiConfiguration(preferences), preferences);
            window.setScene(new Scene(new Pane(), 300, 200));

            return window;
        });
    }

    @AfterEach
    void closeWindows() throws Exception {
        JavaFxTestRuntime.call(() -> {
            spark.hide();

            return null;
        });
        apps.close();
    }

    @Test
    void returnsToTheAppSparkWasOpenedOver() throws Exception {
        OtherAppWindows.switchTo(apps.a());
        showSpark();
        hideSpark();

        assertInUse(apps.a(), apps.b());
    }

    @Test
    void returnsToTheAppUsedWhileSparkWasOpen() throws Exception {
        OtherAppWindows.switchTo(apps.a());
        showSpark();
        OtherAppWindows.switchTo(apps.b());
        OtherAppWindows.switchTo(sparkHandle());
        hideSpark();

        assertInUse(apps.b(), apps.a());
    }

    @Test
    void leavesTheAppInUseAloneWhenSparkIsNotInTheForeground() throws Exception {
        OtherAppWindows.switchTo(apps.a());
        showSpark();
        OtherAppWindows.switchTo(apps.b());
        hideSpark();

        assertInUse(apps.b(), apps.a());
    }

    @Test
    void forgetsTheAppOfAnEarlierOpeningWhenOpenedFromSparksOwnWindow() throws Exception {
        OtherAppWindows.switchTo(apps.a());
        showSpark();
        hideSpark();
        OtherAppWindows.switchTo(apps.b());

        // The tray menu and the pill belong to Spark and may hold the foreground at this moment.
        var ownWindow = JavaFxTestRuntime.call(() -> {
            var stage = new Stage();
            stage.setTitle("Spark own window " + System.nanoTime());
            stage.setScene(new Scene(new Pane(), 100, 50));
            stage.show();

            return stage;
        });
        OtherAppWindows.switchTo(handle(ownWindow));
        showSpark();
        JavaFxTestRuntime.call(() -> {
            ownWindow.close();

            return null;
        });
        hideSpark();

        assertInUse(apps.b(), apps.a());
    }

    private void showSpark() throws Exception {
        OtherAppWindows.allowForegroundChange();
        JavaFxTestRuntime.call(() -> {
            spark.showMainWindow();

            return null;
        });
        OtherAppWindows.awaitForeground(sparkHandle());
    }

    private void hideSpark() throws Exception {
        // A click on the hide button also lets Spark change the foreground window.
        OtherAppWindows.allowForegroundChange();
        JavaFxTestRuntime.call(() -> {
            spark.hideMainWindow();

            return null;
        });
        // Windows settles the foreground a moment after a window closes.
        TimeUnit.MILLISECONDS.sleep(300);
    }

    private HWND sparkHandle() throws Exception {
        return handle(spark);
    }

    private static HWND handle(Stage stage) throws Exception {
        return new HWND(new Pointer(JavaFxTestRuntime.call(() -> NativeWindowUtils.windowHandle(stage))));
    }

    private static void assertInUse(HWND inUse, HWND other) {
        assertTrue(OtherAppWindows.isAbove(inUse, other), "The app in use is covered by the other one");
        assertTrue(inUse.equals(User32.INSTANCE.GetForegroundWindow()), "The app in use lost the keyboard");
    }
}
