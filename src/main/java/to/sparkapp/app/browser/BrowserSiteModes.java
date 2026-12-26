package to.sparkapp.app.browser;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import to.sparkapp.app.utils.SystemUtils;

/** How the open site runs: muted or not, in its mobile or desktop version, and whether it plays sound. */
@RequiredArgsConstructor
final class BrowserSiteModes {
    private final BrowserThread thread;

    private volatile boolean muted;
    private volatile boolean mobile;
    /** Whether the site plays sound, muted or not, on its main page or a page it opened. */
    @Getter
    private volatile boolean playingAudio;
    @Setter
    private Runnable onPlayingAudioChanged;

    /** Applies both modes to a new browser, before its first page loads. */
    void prepare(WindowsBrowser browser) {
        browser.setMuted(muted);
        browser.setMobile(mobile);
    }

    /** Mutes or unmutes the site, now and after the browser restarts. */
    void setMuted(boolean value) {
        if (muted == value) {
            return;
        }

        muted = value;

        // Startup applies the latest value once the browser is ready.
        if (thread.isReady()) {
            thread.dispatch(this::applyMuted);
        }
    }

    void applyMuted() {
        var webview = thread.getWebview();

        if (SystemUtils.isWindows() && webview != null) {
            webview.windows().setMuted(muted);
        }
    }

    /** Shows the site's mobile or desktop version; a page already open is loaded again in that version. */
    void setMobile(boolean value) {
        if (mobile == value) {
            return;
        }

        mobile = value;

        // Startup applies the latest value before the first page loads.
        if (thread.isReady()) {
            thread.dispatch(this::applyMobile);
        }
    }

    private void applyMobile() {
        var webview = thread.getWebview();

        if (SystemUtils.isWindows() && webview != null) {
            webview.windows().setMobile(mobile);
            webview.windows().reloadPage();
        }
    }

    void playingAudioChanged(boolean playing) {
        if (playingAudio == playing) {
            return;
        }

        playingAudio = playing;

        if (onPlayingAudioChanged != null) {
            onPlayingAudioChanged.run();
        }
    }
}
