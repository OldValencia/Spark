package to.sparkapp.app.ui.settings.components;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;

import javafx.stage.FileChooser;
import lombok.extern.slf4j.Slf4j;
import to.sparkapp.app.config.AppPreferences;
import to.sparkapp.app.config.SettingsExport;
import to.sparkapp.app.config.SettingsImport;
import to.sparkapp.app.ui.dialogs.ShellMessageDialog;
import to.sparkapp.app.utils.AfterExit;
import to.sparkapp.app.utils.SystemUtils;

/**
 * Saves the sites and preferences to a ZIP file, and brings them back from one.
 */
@Slf4j
public final class BackupSettingsCard extends SettingsCard {
    private static final String EXPORT_TITLE = "Export settings";
    private static final String IMPORT_TITLE = "Import settings";

    private final AppPreferences preferences;
    private final Runnable quit;

    public BackupSettingsCard(AppPreferences preferences, Runnable quit) {
        this.preferences = preferences;
        this.quit = quit;
        addRow(new SettingsRow(EXPORT_TITLE, "Save your sites and preferences to a ZIP file",
                new AnimatedSettingsButton("Export…", this::export)));
        addRow(new SettingsRow(IMPORT_TITLE, "Replace your sites and preferences with those from a ZIP file",
                new AnimatedSettingsButton("Import…", this::importSettings)));
    }

    private void export() {
        var target = chooseTarget();

        if (target == null) {
            return;
        }

        preferences.flush();

        try {
            new SettingsExport().writeTo(target.toPath());
            showExported(target);
        } catch (IOException | RuntimeException failure) {
            log.error("Could not export settings", failure);
            showFailure();
        }
    }

    private void importSettings() {
        var archive = chooser(IMPORT_TITLE).showOpenDialog(getScene().getWindow());

        if (archive == null) {
            return;
        }

        try {
            new SettingsImport().prepare(archive.toPath());
            showImported();
        } catch (IOException | RuntimeException failure) {
            log.error("Could not import settings", failure);
            showImportFailure();
        }
    }

    private void showImported() {
        var dialog = new ShellMessageDialog(getScene().getWindow(), "Settings are ready", "Later")
                .text("The imported sites and preferences replace yours when Spark starts again.")
                .hint("Finish or copy any unsent text before that.");

        if (AfterExit.canRestartSpark()) {
            dialog.confirm("Restart Spark", () -> {
                AfterExit.restartSpark();
                quit.run();
            });
        } else {
            dialog.confirm("Quit Spark", quit);
        }

        dialog.show();
    }

    private void showImportFailure() {
        new ShellMessageDialog(getScene().getWindow(), "Settings could not be imported", "OK")
                .text("Choose a ZIP file that Spark exported. A file from a newer Spark needs that version. " +
                        "The application log has the details.")
                .show();
    }

    private File chooseTarget() {
        var chooser = chooser(EXPORT_TITLE);
        chooser.setInitialFileName(SettingsExport.suggestedFileName());

        return chooser.showSaveDialog(getScene().getWindow());
    }

    private static FileChooser chooser(String title) {
        var chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("ZIP archive", "*.zip"));

        var downloads = new File(System.getProperty("user.home"), "Downloads");

        if (downloads.isDirectory()) {
            chooser.setInitialDirectory(downloads);
        }

        return chooser;
    }

    private void showExported(File target) {
        new ShellMessageDialog(getScene().getWindow(), "Settings exported", "Done")
                .hint(target.getName() + " in " + target.getParent())
                .text("To use them on this or another PC, choose Import in Settings → Backup there.")
                .action("Show file", () -> showInFolder(target))
                .show();
    }

    private void showFailure() {
        new ShellMessageDialog(getScene().getWindow(), "Settings could not be exported", "OK")
                .text("Choose another folder and try again. The application log has the details.")
                .show();
    }

    private static void showInFolder(File target) {
        try {
            if (SystemUtils.isWindows()) {
                new ProcessBuilder("explorer.exe", "/select," + target.getAbsolutePath()).start();
            } else {
                Desktop.getDesktop().open(target.getParentFile());
            }
        } catch (IOException | RuntimeException failure) {
            log.warn("Could not show the exported file", failure);
        }
    }
}
