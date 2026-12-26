package to.sparkapp.app.windows;

import java.util.UUID;
import java.util.function.Supplier;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import lombok.RequiredArgsConstructor;
import to.sparkapp.app.config.AppPreferences;
import to.sparkapp.app.utils.NativeWindowUtils;

@RequiredArgsConstructor
final class QuickAccessPillWindow {
    private final AppPreferences preferences;
    private final Supplier<Rectangle2D> monitor;
    private final Runnable reveal;
    private final Runnable cancelDismissal;
    private final Runnable scheduleDismissal;
    private final Timeline pillAnimation = new Timeline();
    private Stage pill;
    /**
     * The part that slides in and out. It must not be the scene's root: at a fractional display scale Windows rounds
     * the window's size, and JavaFX then resizes a root moved up by its height to twice that height.
     */
    private Button button;
    private boolean pillPreview;
    private boolean pillHiding;

    boolean isShowing() {
        return pill != null && pill.isShowing();
    }

    /** The native window of the shown pill, or 0. */
    long windowHandle() {
        return isShowing() ? NativeWindowUtils.getJavaFXWindowHandle(pill.getTitle()) : 0;
    }

    boolean canDismiss() {
        return pillPreview && isShowing() && !pillHiding;
    }

    void close() {
        hideImmediately();

        if (pill != null) {
            pill.close();
        }
    }

    void show(boolean preview) {
        if (pill == null) {
            pill = new Stage(StageStyle.TRANSPARENT);
            var icon = QuickAccessPillWindow.class.getResource("/app-icons/icon.png");
            pill.getIcons().add(new Image(icon.toExternalForm()));
            pill.setAlwaysOnTop(true);
            pill.setTitle("Spark quick access " + UUID.randomUUID());

            button = new Button("Spark");
            button.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
            button.setAccessibleText("Open Spark");
            button.setStyle("-fx-background-color:#25262a;-fx-text-fill:#dedee5;-fx-background-radius:0 0" +
                    " 10 10;-fx-padding:4 22;-fx-font-size:11;-fx-cursor:hand;");
            button.setOnAction(e -> {
                hideImmediately();
                reveal.run();
            });
            button.setOnMouseEntered(e -> {
                cancelDismissal.run();

                if (pillHiding) {
                    show(true);
                }
            });
            button.setOnMouseExited(e -> {
                if (!preferences.isTopPill()) {
                    scheduleDismissal.run();
                }
            });
            pill.setScene(new Scene(transparentRoot(button), 100, 26, Color.TRANSPARENT));
        }

        pill.setX(monitor.get().getMinX() + (monitor.get().getWidth() - 100) / 2);
        pill.setY(monitor.get().getMinY());

        boolean animate = !pill.isShowing() || pillHiding;
        pillPreview = preview;
        pillHiding = false;

        long foreground = NativeWindowUtils.foregroundWindow();

        if (!pill.isShowing()) {
            button.setTranslateY(preview ? -26 : 0);
            button.setOpacity(preview ? 0 : 1);
            pill.show();
            NativeWindowUtils.makeNonActivatingToolWindow(pill.getTitle());
            NativeWindowUtils.restoreForeground(foreground);
        }

        if (!preview) {
            pillAnimation.stop();
            button.setTranslateY(0);
            button.setOpacity(1);
        } else if (animate) {
            animate(true);
        }
    }

    private static StackPane transparentRoot(Button content) {
        var root = new StackPane(content);
        root.setStyle("-fx-background-color:transparent;");

        return root;
    }

    void animate(boolean show) {
        pillAnimation.stop();
        pillHiding = !show;

        double offset = show ? 0 : -26;
        double opacity = show ? 1 : 0;

        if (preferences.isReducedMotion()) {
            button.setTranslateY(offset);
            button.setOpacity(opacity);

            if (!show) {
                pill.hide();
                pillPreview = false;
                pillHiding = false;
            }

            return;
        }

        pillAnimation.getKeyFrames().setAll(new KeyFrame(Duration.millis(150),
                new KeyValue(button.translateYProperty(), offset, Interpolator.EASE_OUT),
                new KeyValue(button.opacityProperty(), opacity, Interpolator.EASE_OUT)));
        pillAnimation.setOnFinished(e -> {
            if (!show) {
                pill.hide();
                pillPreview = false;
                pillHiding = false;
            }
        });
        pillAnimation.playFromStart();
    }

    void hideImmediately() {
        cancelDismissal.run();
        pillAnimation.stop();
        pillPreview = false;
        pillHiding = false;

        if (pill != null) {
            pill.hide();
        }
    }
}
