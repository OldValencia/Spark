package to.sparkapp.app.browser;

import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import javafx.application.Platform;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import to.sparkapp.app.config.AiConfiguration.AiConfig;
import to.sparkapp.app.config.AppPreferences;
import to.sparkapp.app.extensions.ExtensionManager;
import to.sparkapp.app.utils.SystemUtils;

/**
 * One site's browser as the rest of Spark sees it. The parts do the work: {@link BrowserThread} owns the native
 * browser, {@link BrowserPageState} follows the page, {@link BrowserVisibility} shows it in Spark's window,
 * {@link BrowserSiteModes} holds sound and the mobile version.
 */
@Slf4j
public class WebviewManager {
    private static final int PAGE_NAMES_TIMEOUT_SECONDS = 2;
    private static final int SITE_DATA_TIMEOUT_SECONDS = 15;
    private static final int UNSENT_TEXT_TIMEOUT_SECONDS = 10;

    private final BrowserPresentation presentation;
    private final WebviewZoomManager zoomManager;
    private final WebviewNavigator navigator;
    private final BrowserVisibility visibility;

    private final BrowserThread thread = new BrowserThread(new Lifecycle());
    private final BrowserOperations operations = new BrowserOperations(thread);
    private final BrowserPageState page = new BrowserPageState(thread::isDisposed, this::navigated);
    private final BrowserSiteModes modes = new BrowserSiteModes(thread);
    private final StartPageReturn startPageReturn = new StartPageReturn(new LeavablePage());

    @Getter
    private final InstalledExtensions extensions = new InstalledExtensions(operations);
    @Getter
    private volatile boolean extraPageOpen;

    @Setter
    private Runnable onReadyCallback;
    @Setter
    private Consumer<Boolean> onExtraPageChanged;
    @Setter
    private Consumer<SiteShortcut> onSiteShortcut;

    public WebviewManager(AppPreferences appPreferences) {
        this.presentation = new BrowserPresentation(appPreferences);
        this.zoomManager = new WebviewZoomManager(appPreferences, new BrowserZoomRenderer(thread)::render);
        this.navigator = new WebviewNavigator(this::dispatch, this::loadURL, this::reapplyDocumentZoom);
        this.visibility = new BrowserVisibility(thread, page, presentation, startPageReturn, appPreferences);
    }

    // Starting, running and closing

    public void init(String startUrl, long parentHandle, int x, int y, int width, int height) {
        if (thread.isDisposed()) {
            return;
        }

        presentation.initialize(parentHandle, x, y, width, height);
        thread.start(startUrl);
    }

    public void dispatch(Runnable action) {
        thread.dispatch(action);
    }

    public void eval(String js) {
        thread.eval(js);
    }

    public void shutdown(Runnable onComplete) {
        thread.shutdown(navigator::shutdown, onComplete);
    }

    /** The native browser, or null while there is none. */
    Webview webview() {
        return thread.getWebview();
    }

    private void observeWindowsBrowser(Webview webview) {
        if (!SystemUtils.isWindows()) {
            return;
        }

        var browser = webview.windows();
        // Set before the first navigation, so the page never appears at the wrong size.
        browser.setZoomFactor(zoomManager.currentFactor());
        modes.prepare(browser);
        browser.observeAudio(playing -> Platform.runLater(() -> modes.playingAudioChanged(playing)));
        browser.setPresentation(false, presentation.wantsLowMemory());
        browser.observeProcessFailures(page::processFailed);
        browser.observeShortcuts(this::siteShortcutPressed);
        browser.observeTitles(page::titleChanged);
        browser.observe(page::navigationStarting,
                (id, success) -> page.navigationCompleted(id, success, browser::source));
        browser.observeDocument(id -> page.documentReady(id, browser::source));
        browser.observeSource(url -> Platform.runLater(() -> navigated(url)));
        browser.setExtraPageChanged(extra -> {
            extraPageOpen = extra;
            Platform.runLater(() -> extraPageChanged(extra));
        });
    }

    private void siteShortcutPressed(SiteShortcut shortcut) {
        var handler = onSiteShortcut;

        if (handler != null) {
            Platform.runLater(() -> handler.accept(shortcut));
        }
    }

    // The page on screen

    public boolean isLoading() {
        return page.isLoading();
    }

    public boolean isPagePresentable() {
        return page.isPresentable();
    }

    public String getLoadError() {
        return page.getLoadError();
    }

    public void setOnPagePresentable(Runnable callback) {
        page.setOnPresentable(callback);
    }

    public void setOnLoadingChanged(Consumer<Boolean> callback) {
        page.setOnLoadingChanged(callback);
    }

    public void setOnLoadError(Consumer<String> callback) {
        page.setOnLoadError(callback);
    }

    /** The callback runs when a page of the site changes its title after the site first finished loading. */
    public void setOnPageUpdated(Runnable callback) {
        page.setOnPageUpdated(callback);
    }

    public void allowPagePresentation() {
        page.allowPresentation();
    }

    public void loadURL(String url) {
        dispatch(() -> webview().loadURL(url));
    }

    public void goBack() {
        dispatch(() -> {
            if (SystemUtils.isWindows()) {
                webview().windows().back();
            } else {
                webview().eval("history.back()");
            }
        });
    }

    public void stopLoading() {
        dispatch(() -> {
            if (SystemUtils.isWindows()) {
                webview().windows().stop();
            }
        });
    }

    public void reload() {
        if (thread.isDisposed()) {
            return;
        }

        page.retrying();

        if (!thread.isRunning()) {
            thread.startAfresh(navigator.getCurrentUrl());

            return;
        }

        dispatch(() -> {
            if (page.isBrowserLost()) {
                thread.restart();
            } else {
                page.recovered();
                webview().loadURL(navigator.getCurrentUrl());
            }
        });
    }

    /** The title and site name of the page on screen; empty when they cannot be read in time. */
    public CompletableFuture<PageNames> pageNames() {
        return operations.run(PageNames::read, PAGE_NAMES_TIMEOUT_SECONDS).exceptionally(error -> {
            log.warn("Could not read the page's names: {}", error.getMessage());

            return PageNames.NONE;
        });
    }

    // The site's address, and pages outside the site

    public void setCurrentConfig(AiConfig config, String targetUrl) {
        zoomManager.showSite(config.id());
        navigator.setCurrentConfig(config, targetUrl);
    }

    /** The address of the page this browser shows, or {@code about:blank} before the first page. */
    public String getCurrentUrl() {
        return navigator.getCurrentUrl();
    }

    /** The address of the page on screen, or null while a page the site opened has not reported one. */
    public String getPageUrl() {
        return navigator.getPageUrl();
    }

    public void setOnUrlChanged(Consumer<String> callback) {
        navigator.setOnUrlChanged(callback);
    }

    public boolean isExternalPage(String url) {
        return navigator.isExternalPage(url);
    }

    public boolean isExternalPage() {
        return navigator.isExternalPage();
    }

    /** Whether the page on screen was opened by the site or belongs to another site. */
    public boolean isOffSite() {
        return extraPageOpen || navigator.isExternalPage();
    }

    /** Leaves a page that is not on the site: closes a page the site opened, or opens the last page on the site. */
    public void returnToSite() {
        if (extraPageOpen) {
            closeExtraPage();
        } else if (navigator.isExternalPage()) {
            navigator.returnToSitePage();
        }
    }

    public void closeExtraPage() {
        dispatch(() -> {
            if (SystemUtils.isWindows()) {
                webview().windows().closeExtraPage();
            }
        });
    }

    private void navigated(String url) {
        navigator.handleUrlChange(url);
    }

    private void extraPageChanged(boolean extra) {
        if (extra) {
            navigator.forgetPageUrl();
        }

        if (onExtraPageChanged != null) {
            onExtraPageChanged.accept(extra);
        }
    }

    // Visibility, focus and memory

    public void setVisible(boolean visible) {
        visibility.setVisible(visible);
    }

    public void updateBounds(int x, int y, int width, int height) {
        visibility.updateBounds(x, y, width, height);
    }

    public void hibernate() {
        visibility.hibernate();
    }

    public void wakeup(long parentHandle) {
        visibility.wakeup(parentHandle, navigator.getCurrentUrl());
    }

    /** Whether the page stays awake for a while once hidden; a hidden page applies the change at once. */
    public void setAwakeInBackground(boolean awake) {
        visibility.setAwakeInBackground(awake);
    }

    /** Whether the site goes back to its start page after an hour out of sight. */
    public void setReturningToStart(boolean returning) {
        startPageReturn.setEnabled(returning);
    }

    public void refreshResourcePolicy() {
        visibility.refresh();
    }

    public void focusBrowser() {
        visibility.focus(null);
    }

    /** Moves keyboard focus into the page; the callback learns whether the page took it. */
    public void focusBrowser(Consumer<Boolean> completed) {
        visibility.focus(completed);
    }

    // Sound and the mobile version

    public void setMuted(boolean value) {
        modes.setMuted(value);
    }

    public void setMobile(boolean value) {
        modes.setMobile(value);
    }

    public boolean isPlayingAudio() {
        return modes.isPlayingAudio();
    }

    public void setOnPlayingAudioChanged(Runnable callback) {
        modes.setOnPlayingAudioChanged(callback);
    }

    // Zoom

    public void setZoomCallback(Consumer<Double> callback) {
        zoomManager.setZoomCallback(callback);
    }

    public double getZoomPercent() {
        return zoomManager.getZoomPercent();
    }

    public void zoomIn() {
        zoomManager.handleZoomCommand("up");
    }

    public void zoomOut() {
        zoomManager.handleZoomCommand("down");
    }

    public void resetZoom() {
        zoomManager.resetZoom();
    }

    public void refreshZoom() {
        zoomManager.refresh();
    }

    /** CSS zoom belongs to each document. The native zoom on Windows survives navigation. */
    private void reapplyDocumentZoom() {
        if (!SystemUtils.isWindows()) {
            zoomManager.apply();
        }
    }

    // Cookies and stored data

    /**
     * Clears one site's cookies and stored data. The profile is shared, so this browser can clear any site.
     *
     * @param host    the site's host without {@code www.}; its subdomains are cleared too
     * @param origins origins whose storage is cleared, besides those of the site's cookies
     */
    public CompletableFuture<Void> clearSiteData(String host, Collection<String> origins) {
        return operations.run(core -> SiteDataCleaner.clear(core, host, origins), SITE_DATA_TIMEOUT_SECONDS);
    }

    public void clearBrowsingData(Consumer<Boolean> completed) {
        dispatch(() -> {
            try {
                webview().windows().clearBrowsingData(success -> Platform.runLater(() -> completed.accept(success)));
            } catch (Exception failure) {
                log.error("Could not clear browser data", failure);
                Platform.runLater(() -> completed.accept(false));
            }
        });
    }

    private final class Lifecycle implements BrowserLifecycle {
        @Override
        public void starting() {
            page.browserStarting();
        }

        @Override
        public void created(Webview webview) {
            presentation.setNativeHandle(webview.getNativeWindowPointer());
            presentation.attach(true);
            observeWindowsBrowser(webview);
            BrowserPageBindings.install(webview, navigator, zoomManager, () -> page.setLoading(false));
            webview.setInitScript(BrowserPageScripts.INIT_SCRIPT);
        }

        @Override
        public void ready() {
            if (SystemUtils.isWindows() && !Boolean.getBoolean("spark.nativeTests")) {
                ExtensionManager.instance().start(WebviewManager.this);
            }
        }

        @Override
        public void published() {
            zoomManager.apply();
            presentation.attach(false);
            visibility.apply();
            modes.applyMuted();

            if (onReadyCallback != null) {
                onReadyCallback.run();
            }
        }

        @Override
        public void failed() {
            page.browserFailed();
        }

        @Override
        public void finishing() {
            extraPageOpen = false;
        }

        @Override
        public void finished() {
            presentation.setNativeHandle(0L);
        }

        @Override
        public String restartUrl() {
            return navigator.getCurrentUrl();
        }
    }

    private final class LeavablePage implements StartPageReturn.Page {
        @Override
        public boolean canLeave() {
            return thread.isReady() && !thread.isDisposed() && !isPlayingAudio() && !extraPageOpen &&
                    !navigator.isOnStartPage();
        }

        @Override
        public CompletableFuture<Boolean> hasUnsentText() {
            return operations.run(UnsentText::find, UNSENT_TEXT_TIMEOUT_SECONDS);
        }

        @Override
        public void openStartPage() {
            page.expectFirstPage();
            navigator.openStartPage();
        }
    }
}
