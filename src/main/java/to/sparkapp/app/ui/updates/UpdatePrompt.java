package to.sparkapp.app.ui.updates;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CancellationException;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.stage.Window;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import to.sparkapp.app.config.AppPreferences;
import to.sparkapp.app.ui.dialogs.ShellMessageDialog;
import to.sparkapp.app.updates.InstallerDownload;
import to.sparkapp.app.updates.Release;
import to.sparkapp.app.updates.Releases;
import to.sparkapp.app.utils.AfterExit;
import to.sparkapp.app.utils.SystemUtils;
import to.sparkapp.app.utils.UrlUtils;

/** Tells the user about a new release, downloads its installer and hands over to it. */
@Slf4j
@RequiredArgsConstructor
public final class UpdatePrompt {
    /** Tells the installer that the user has agreed already: it asks nothing and starts Spark at the end. */
    private static final String UPDATE_ARGUMENT = "/UPDATE=1";

    private final Window owner;
    private final AppPreferences preferences;
    private final Runnable quit;

    /** Looks for a new release in the background; without one, or without a connection, nothing is shown. */
    public void check() {
        Thread.ofVirtual().name("update-check").start(() -> {
            deleteLeftovers();

            try {
                new Releases().newerThanInstalled()
                        .filter(release -> !release.tag().equals(preferences.getSkippedUpdate()))
                        .ifPresent(release -> Platform.runLater(() -> offerOnceVisible(release)));
            } catch (Exception failure) {
                log.warn("Update check failed: {}", failure.toString());
            }
        });
    }

    /** The installer that has just started this Spark may still be running; its file then waits for the next start. */
    private static void deleteLeftovers() {
        try {
            new InstallerDownload().deleteLeftovers();
        } catch (IOException inUse) {
            log.info("The installer of the last update stays for now: {}", inUse.toString());
        }
    }

    /** Spark may start hidden; the question then waits for its window. */
    private void offerOnceVisible(Release release) {
        if (owner.isShowing()) {
            offer(release);

            return;
        }

        owner.showingProperty().addListener(new ChangeListener<>() {
            @Override
            public void changed(ObservableValue<? extends Boolean> showing, Boolean before,
                                Boolean shown) {
                if (shown) {
                    showing.removeListener(this);
                    Platform.runLater(() -> offer(release));
                }
            }
        });
    }

    private void offer(Release release) {
        var dialog = new ShellMessageDialog(owner, "Spark " + release.tag() + " is available", "Later")
                .action("Skip this version", () -> preferences.setSkippedUpdate(release.tag()));

        if (release.installer() == null || !SystemUtils.isWindows()) {
            dialog.text("You have " + SystemUtils.VERSION + ". The new version is on Spark's download page.")
                    .confirm("Open page", () -> UrlUtils.openLink(release.page()));
        } else {
            dialog.text("You have " + SystemUtils.VERSION + ". Spark downloads the new version, closes, " +
                            "installs it and opens again.")
                    .hint("Finish or copy any unsent text first.")
                    .confirm("Update", () -> download(release));
        }

        dialog.show();
    }

    private void download(Release release) {
        var download = new InstallerDownload();
        var progress = new SimpleStringProperty("Connecting…");
        var dialog = new ShellMessageDialog(owner, "Downloading Spark " + release.tag(), "Cancel").text(progress);
        dialog.setOnHidden(event -> download.cancel());
        dialog.show();

        Thread.ofVirtual().name("update-download").start(() -> {
            try {
                var installer = download.fetch(release,
                        part -> Platform.runLater(() -> progress.set("%.0f %%".formatted(part * 100))));
                Platform.runLater(() -> install(installer, dialog));
            } catch (CancellationException cancelled) {
                log.info("The update download was cancelled");
            } catch (Exception failure) {
                log.error("Could not download the update", failure);
                Platform.runLater(() -> showFailure(release, dialog));
            }
        });
    }

    private void install(Path installer, ShellMessageDialog dialog) {
        // Cancelled just as the download finished.
        if (!dialog.isShowing()) {
            return;
        }

        dialog.close();
        AfterExit.start(List.of(installer.toString(), UPDATE_ARGUMENT));
        quit.run();
    }

    private void showFailure(Release release, ShellMessageDialog dialog) {
        if (!dialog.isShowing()) {
            return;
        }

        dialog.close();
        new ShellMessageDialog(owner, "The update could not be downloaded", "Close")
                .text("Check your connection, or download the new version in your browser.")
                .confirm("Open page", () -> UrlUtils.openLink(release.page()))
                .show();
    }
}
