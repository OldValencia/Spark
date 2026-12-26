package to.sparkapp.app.windows;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import lombok.extern.slf4j.Slf4j;
import to.sparkapp.app.config.AiConfiguration;
import to.sparkapp.app.config.AppPreferences;
import to.sparkapp.app.ui.settings.SettingsPanel;
import to.sparkapp.app.ui.topbar.OffSiteBar;
import to.sparkapp.app.ui.topbar.PageSiteAdder;
import to.sparkapp.app.ui.topbar.SitesEditor;
import to.sparkapp.app.ui.topbar.TopBarArea;
import to.sparkapp.app.ui.topbar.components.AiDock;
import to.sparkapp.app.ui.topbar.components.PageLoadingBar;
import to.sparkapp.app.ui.topbar.utils.AiDockOrderUtils;
import to.sparkapp.app.ui.tutorial.SparkTutorial;
import to.sparkapp.app.ui.updates.UpdatePrompt;
import to.sparkapp.app.ui.webview.FxWebViewPane;
import to.sparkapp.app.utils.ForegroundHandover;
import to.sparkapp.app.utils.GlobalHotkeyManager;
import to.sparkapp.app.utils.NativeWindowUtils;

/** Spark's window: builds its parts, shows and hides them together, and quits the application. */
@Slf4j
public class MainWindow extends Stage {
    public static final int HEIGHT = 700;
    private static final int WIDTH = 860;
    private static final String FALLBACK_SITE = "https://chatgpt.com";

    private final AiConfiguration aiConfiguration;
    private final AppPreferences appPreferences;
    private final SparkTray tray = new SparkTray(this::showMainWindow, this::openSite, this::quit);

    // The parts below exist once initializeOnFX has run.
    private FxWebViewPane fxWebViewPane;
    private PageLoadingBar loadingBar;
    private TopBarHost topBar;
    private SiteKeyboard siteKeyboard;
    private MainWindowPanels panels;
    private TutorialSchedule tutorial;
    private GlobalHotkeyManager globalHotkeyManager;
    private WindowController windowController;
    private WindowFrame frame;
    private WindowAutoHide autoHide;
    private PagePressWatch pagePresses;

    /** The window Spark was opened over, or 0. */
    private long openedOver;
    private boolean externalPage;

    public MainWindow(AiConfiguration aiConfiguration, AppPreferences appPreferences) {
        this.aiConfiguration = aiConfiguration;
        this.appPreferences = appPreferences;

        setTitle("Spark");
        getIcons().add(new Image(MainWindow.class.getResource("/app-icons/icon.png").toExternalForm()));
        initStyle(StageStyle.TRANSPARENT);
        setAlwaysOnTop(appPreferences.isAlwaysOnTop());
        setWidth(WIDTH);
        setHeight(HEIGHT);
        centerOnScreen();

        Platform.setImplicitExit(false);
        focusedProperty().addListener((observable, before, focused) -> focusChanged(focused));
    }

    private void focusChanged(boolean focused) {
        setAlwaysOnTop(appPreferences.isAlwaysOnTop() && (focused || !externalPage));

        if (focused) {
            return;
        }

        if (windowController != null) {
            windowController.cancelInteraction();
        }

        if (topBar != null) {
            topBar.dock().cancelInteraction();
        }
    }

    // Building the window

    public void showWindow() {
        Platform.runLater(this::initializeOnFX);
    }

    private void initializeOnFX() {
        try {
            var root = createRootPane();
            var scene = createScene(root);
            createWindowControls(root, scene);
            createPage(root);
            startGlobalHotkey();
            createPanels();
            createTopBar(root, scene);
            createTutorial();
            tray.show();
            showAtStartup();
            checkForUpdates();
        } catch (Exception e) {
            log.error("Failed to initialize application", e);
            System.exit(1);
        }
    }

    private BorderPane createRootPane() {
        var pane = new BorderPane();
        pane.setPadding(new Insets(0, 5, 0, 5));
        frame = new WindowFrame(pane, appPreferences::isReducedMotion);

        return pane;
    }

    private Scene createScene(BorderPane root) {
        var scene = new Scene(root, WIDTH, HEIGHT, Color.TRANSPARENT);
        scene.getStylesheets().add(getClass().getResource("/css/shell.css").toExternalForm());
        setScene(scene);

        return scene;
    }

    private void createWindowControls(BorderPane root, Scene scene) {
        windowController = new WindowController(this, appPreferences);
        windowController.setOnReveal(this::showMainWindow);
        windowController.dockedProperty().addListener((observable, before, docked) -> frame.setDocked(docked));
        autoHide = new WindowAutoHide(this, appPreferences, windowController, () -> externalPage,
                this::hideMainWindow);

        var foot = createFoot();
        root.setBottom(foot);
        windowController.installResize(scene, foot);
        frame.setDocked(windowController.isDocked());
    }

    /** The strip under the page with a grip, for resizing the window. */
    private static StackPane createFoot() {
        var grip = new Region();
        grip.setPrefSize(36, 3);
        grip.setMaxSize(36, 3);
        grip.setStyle("-fx-background-color:#90909c77;-fx-background-radius:3;");

        var foot = new StackPane(grip);
        foot.setMinHeight(12);
        foot.setPrefHeight(12);
        foot.setMaxHeight(12);

        return foot;
    }

    private void createPage(BorderPane root) {
        fxWebViewPane = new FxWebViewPane(startUrl(), appPreferences);
        loadingBar = new PageLoadingBar(appPreferences::isReducedMotion);
        topBar = new TopBarHost(aiConfiguration, fxWebViewPane, loadingBar, this::newTopBar);
        siteKeyboard = new SiteKeyboard(this, topBar);

        fxWebViewPane.setOnExternalPage(this::setExternalPage);
        fxWebViewPane.setOnEditSite(sitesEditor()::edit);
        fxWebViewPane.setOnSiteShown(windowController::showSite);
        fxWebViewPane.setOnSiteAudioChanged(topBar::refreshSound);
        fxWebViewPane.setOnSiteShortcut(siteKeyboard::perform);
        fxWebViewPane.setOnSiteUpdated(this::siteUpdated);
        fxWebViewPane.pageLoadingProperty().addListener(
                (observable, before, loading) -> loadingBar.setLoading(loading));
        // A click in the site's page closes Spark's menus, as a click anywhere else in Spark does.
        pagePresses = new PagePressWatch(fxWebViewPane, topBar::closeMenus);
        root.setCenter(pageArea());

        if (appPreferences.isStartApplicationHiddenEnabled()) {
            fxWebViewPane.onWindowHidden();
        }
    }

    private String startUrl() {
        var lastUrl = appPreferences.isRememberLastAi() ? appPreferences.getLastUrl() : null;

        if (lastUrl != null) {
            return lastUrl;
        }

        var sites = aiConfiguration.getConfigurations();

        return sites.isEmpty() || sites.getFirst().url() == null ? FALLBACK_SITE : sites.getFirst().url();
    }

    /** The page, with the bar that leads back to the site above it while the page is not on its site. */
    private VBox pageArea() {
        var adder = new PageSiteAdder(fxWebViewPane, sitesEditor(), topBar::setSiteToOpen);
        var offSitePage = fxWebViewPane.offSitePageProperty();
        offSitePage.addListener((observable, before, shown) -> topBar.offSitePageChanged(before, shown));
        VBox.setVgrow(fxWebViewPane, Priority.ALWAYS);

        return new VBox(new OffSiteBar(offSitePage, fxWebViewPane::returnToSite, adder::add), fxWebViewPane);
    }

    private SitesEditor sitesEditor() {
        return new SitesEditor(this, aiConfiguration, topBar::sitesChanged);
    }

    private void startGlobalHotkey() {
        try {
            globalHotkeyManager = new GlobalHotkeyManager(this, appPreferences);
            globalHotkeyManager.start();
        } catch (Exception | UnsatisfiedLinkError e) {
            log.warn("Failed to initialize global hotkey manager", e);
        }
    }

    private void createPanels() {
        var settings = new SettingsPanel(appPreferences, globalHotkeyManager);
        settings.setOnRememberLastAiChanged(appPreferences::setRememberLastAi);
        settings.setOnClearCookies(fxWebViewPane::clearCookies);
        settings.setOnBackgroundMemoryChanged(fxWebViewPane::refreshResourcePolicy);
        settings.setOnSoundChanged(this::soundChanged);
        settings.setOnPillSettingsChanged(windowController::refreshPill);
        settings.setOnAppearanceChanged(this::appearanceChanged);
        settings.setOnZoomEnabledChanged(enabled -> fxWebViewPane.refreshZoom());
        settings.setOnShowTutorial(this::replayTutorial);
        settings.setOnQuit(this::quit);

        panels = new MainWindowPanels(this, settings, fxWebViewPane::extensionBrowser);
    }

    private void createTopBar(BorderPane root, Scene scene) {
        topBar.setOnAccentChanged(this::showSiteAccent);
        topBar.setOnSitesArranged(this::refreshTraySites);
        topBar.setOnReloading(() -> tutorial.cancel());
        root.setTop(topBar.install());
        scene.addEventFilter(KeyEvent.KEY_PRESSED, siteKeyboard::keyPressed);
    }

    private TopBarArea newTopBar() {
        return new TopBarArea(aiConfiguration, fxWebViewPane, this, appPreferences, panels::toggleSettings,
                this::hideMainWindow, windowController, topBar::sitesChanged, panels::toggleExtensions);
    }

    private void createTutorial() {
        var tour = new SparkTutorial(this, appPreferences, topBar::topBar, panels::openSettings);
        tutorial = new TutorialSchedule(tour, appPreferences, () -> isShowing() && !isHiding());
    }

    private void showAtStartup() {
        if (appPreferences.isStartApplicationHiddenEnabled()) {
            windowController.refreshPill();
        } else {
            showMainWindow();
        }
    }

    private void checkForUpdates() {
        if (appPreferences.isCheckUpdatesOnStartupEnabled()) {
            new UpdatePrompt(this, appPreferences, this::quit).check();
        }
    }

    // Showing and hiding

    /** Shows the main window and wakes up the page. */
    public void showMainWindow() {
        showMainWindow(System.nanoTime());
    }

    public void showMainWindow(long requestedAt) {
        if (!isShowing()) {
            openedOver = NativeWindowUtils.isSparkForeground() ? 0 : NativeWindowUtils.foregroundWindow();
        }

        if (autoHide != null) {
            autoHide.shown();
        }

        if (windowController != null) {
            windowController.opening();
        }

        setAlwaysOnTop(appPreferences.isAlwaysOnTop());
        tray.clearUpdates();
        show();
        setIconified(false);
        toFront();
        requestFocus();

        if (fxWebViewPane != null) {
            fxWebViewPane.onWindowRestored(requestedAt);
        }

        if (tutorial != null) {
            tutorial.startIfPending();
        }
    }

    /** Hides the main window and lets the page rest. */
    public void hideMainWindow() {
        if (windowController == null) {
            finishHide();

            return;
        }

        autoHide.cancel();

        if (tutorial != null) {
            tutorial.cancel();
        }

        if (topBar != null) {
            topBar.closeMenus();
        }

        if (panels != null) {
            panels.close();
        }

        windowController.hide(this::finishHide);
    }

    public boolean isHiding() {
        return windowController != null && windowController.getVisibility() == WindowController.Visibility.CLOSING;
    }

    private void finishHide() {
        ForegroundHandover.toAppUnderSpark(openedOver);

        if (fxWebViewPane != null) {
            fxWebViewPane.onWindowHidden();
        }

        hide();
    }

    private void setExternalPage(boolean external) {
        externalPage = external;
        setAlwaysOnTop(appPreferences.isAlwaysOnTop() && (!external || isFocused()));
    }

    // Input and news from other parts

    public void onGlobalMousePressed() {
        if (autoHide != null) {
            autoHide.onGlobalMousePressed();
        }
    }

    public void onGlobalMouseMoved(double x, double y, long recordedAtNanos) {
        if (autoHide != null) {
            autoHide.onGlobalMouseMoved(x, y, recordedAtNanos);
        }
    }

    private void replayTutorial() {
        panels.close();
        tutorial.replay();
    }

    private void soundChanged() {
        fxWebViewPane.refreshSound();
        topBar.refreshSound();
    }

    private void appearanceChanged() {
        windowController.refreshMotion();
        fxWebViewPane.refreshAppearance();
        topBar.refreshAppearance();
    }

    private void showSiteAccent(Color accent) {
        frame.showAccent(accent);
        loadingBar.setAccent(accent);
    }

    private void siteUpdated(String siteId) {
        topBar.dock().markUpdated(siteId);

        if (!isShowing() || isHiding()) {
            aiConfiguration.getConfigurations().stream()
                    .filter(site -> site.id().equals(siteId))
                    .findFirst()
                    .ifPresent(site -> tray.markUpdated(site.name()));
        }
    }

    private void refreshTraySites() {
        tray.showSites(AiDockOrderUtils.applyCustomOrder(aiConfiguration.getConfigurations(), appPreferences));
    }

    /** Opens a site from the tray: switch first, so the previous site never flashes. */
    private void openSite(String siteId) {
        if (topBar != null) {
            topBar.dock().selectSite(siteId);
        }

        showMainWindow();
    }

    // Quitting

    /** Quits Spark, as the tray menu does. */
    public void quit() {
        log.info("Starting application shutdown...");
        ShutdownWatchdog.start();

        stopGlobalHotkey();
        closeParts();
        hide();
        AiDock.clearIconCache();
        appPreferences.flush();
        tray.close();
        closePage();
    }

    private void stopGlobalHotkey() {
        if (globalHotkeyManager == null) {
            return;
        }

        try {
            globalHotkeyManager.stop();
            log.info("Global hotkey manager stopped");
        } catch (Exception e) {
            log.error("Error stopping hotkey manager", e);
        }
    }

    private void closeParts() {
        if (pagePresses != null) {
            pagePresses.close();
        }

        if (panels != null) {
            panels.close();
        }

        if (windowController != null) {
            windowController.dispose();
            autoHide.cancel();
        }

        if (topBar != null) {
            topBar.dispose();
        }
    }

    private void closePage() {
        if (fxWebViewPane == null) {
            Platform.exit();

            return;
        }

        try {
            fxWebViewPane.shutdown(() -> {
                log.info("Webview shutdown complete");
                Platform.exit();
            });
        } catch (Exception e) {
            log.error("Error initiating Webview shutdown", e);
            System.exit(0);
        }
    }
}
