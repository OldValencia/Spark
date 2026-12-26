package to.sparkapp.app.windows;

import java.util.function.Supplier;

import javafx.stage.Stage;
import to.sparkapp.app.browser.WebviewManager;
import to.sparkapp.app.ui.extensions.ExtensionsPanel;
import to.sparkapp.app.ui.settings.SettingsPanel;
import to.sparkapp.app.utils.SystemUtils;

/** The Settings and Extensions windows over the main one: one at a time, closed when it moves or goes away. */
final class MainWindowPanels {
    private final Stage owner;
    private final Supplier<WebviewManager> extensionBrowser;
    private final SettingsWindow settings;
    private ExtensionsPanel extensionsPanel;
    private SettingsWindow extensions;

    MainWindowPanels(Stage owner, SettingsPanel settingsPanel, Supplier<WebviewManager> extensionBrowser) {
        this.owner = owner;
        this.extensionBrowser = extensionBrowser;
        settings = new SettingsWindow(owner, settingsPanel);

        closeWithOwner();
    }

    private void closeWithOwner() {
        owner.setOnCloseRequest(event -> close());
        owner.xProperty().addListener(observable -> close());
        owner.yProperty().addListener(observable -> close());
        owner.iconifiedProperty().addListener((observable, before, iconified) -> {
            if (iconified) {
                close();
            }
        });
        owner.showingProperty().addListener((observable, before, showing) -> {
            if (!showing) {
                close();
            }
        });
    }

    void close() {
        settings.close();
        closeExtensions();
    }

    void openSettings() {
        closeExtensions();

        if (!settings.isOpen()) {
            settings.open();
        }
    }

    void toggleSettings() {
        if (settings.isOpen()) {
            settings.close();
        } else {
            openSettings();
        }
    }

    void toggleExtensions() {
        if (!SystemUtils.isWindows()) {
            return;
        }

        // Built on first use: most sessions never open it.
        if (extensions == null) {
            extensionsPanel = new ExtensionsPanel(extensionBrowser);
            extensions = new SettingsWindow(owner, extensionsPanel, "Extensions");
        }

        settings.close();

        if (extensions.isShowing()) {
            extensions.close();
        } else {
            extensions.open();
            extensionsPanel.refresh();
        }
    }

    private void closeExtensions() {
        if (extensions != null) {
            extensions.close();
        }
    }
}
