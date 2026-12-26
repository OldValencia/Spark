package to.sparkapp.app.windows;

import java.util.function.Consumer;
import java.util.function.Supplier;

import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import to.sparkapp.app.config.AiConfiguration;
import to.sparkapp.app.ui.topbar.TopBarArea;
import to.sparkapp.app.ui.topbar.components.AiDock;
import to.sparkapp.app.ui.topbar.components.MascotReaction;
import to.sparkapp.app.ui.topbar.components.PageLoadingBar;
import to.sparkapp.app.ui.webview.FxWebViewPane;
import to.sparkapp.app.ui.webview.OffSitePage;

/** Holds the bar at the top of the window, and builds it again whenever the list of sites changes. */
@Slf4j
@RequiredArgsConstructor
final class TopBarHost {
    private final AiConfiguration sites;
    private final FxWebViewPane page;
    private final PageLoadingBar loadingBar;
    private final Supplier<TopBarArea> factory;
    private final StackPane area = new StackPane();

    private TopBarArea topBar;
    /** A site added from a page, opened once the tabs are reloaded. */
    @Setter
    private String siteToOpen;
    @Setter
    private Consumer<Color> onAccentChanged;
    /** Runs when the tabs are built and when their order changes. */
    @Setter
    private Runnable onSitesArranged;
    /** Runs before the tabs are built again. */
    @Setter
    private Runnable onReloading;

    StackPane install() {
        topBar = factory.get();
        topBar.getDock().setOnAccentChanged(onAccentChanged);
        topBar.getDock().addOrderListener(onSitesArranged);
        onSitesArranged.run();
        area.getChildren().setAll(topBar, loadingBar);
        StackPane.setAlignment(loadingBar, Pos.BOTTOM_LEFT);

        return area;
    }

    /** Reads the sites again, with their icons, and shows their new tabs. */
    void sitesChanged() {
        Platform.runLater(() -> {
            AiDock.clearIconCache();
            reload();
        });
    }

    private void reload() {
        var sitesBefore = sites.getConfigurations().size();
        sites.reload();
        page.reconcileSites(sites.getConfigurations());

        onReloading.run();
        topBar.dispose();
        install();
        openAddedSite();
        reactToSiteCount(sitesBefore);
        log.info("TopBar reloaded with {} providers", sites.getConfigurations().size());
    }

    private void openAddedSite() {
        if (siteToOpen != null) {
            topBar.getDock().selectSite(siteToOpen);
            siteToOpen = null;
        }
    }

    /** Sparky cheers a new site and waves a removed one goodbye, after the bar has settled on the open site. */
    private void reactToSiteCount(int before) {
        var after = sites.getConfigurations().size();

        if (after == before) {
            return;
        }

        var reaction = after > before ? MascotReaction.HAPPY : MascotReaction.FAREWELL;
        Platform.runLater(() -> topBar.getMascot().react(reaction));
    }

    /** Sparky is surprised when a site sends the page to another website or opens a page of its own. */
    void offSitePageChanged(OffSitePage before, OffSitePage shown) {
        if (before == null && shown != null && topBar != null) {
            topBar.getMascot().react(MascotReaction.SURPRISED);
        }
    }

    TopBarArea topBar() {
        return topBar;
    }

    AiDock dock() {
        return topBar.getDock();
    }

    void openSiteList() {
        topBar.openSiteList();
    }

    void closeMenus() {
        topBar.closeMenus();
    }

    void refreshSound() {
        topBar.getDock().refreshSound();
    }

    void refreshAppearance() {
        topBar.refreshAppearance();
    }

    void dispose() {
        topBar.dispose();
    }
}
