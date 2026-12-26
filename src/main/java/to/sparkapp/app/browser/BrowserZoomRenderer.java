package to.sparkapp.app.browser;

import java.util.Locale;

import lombok.RequiredArgsConstructor;
import to.sparkapp.app.utils.SystemUtils;

/** Draws the page at a zoom factor: natively on Windows, with CSS elsewhere. */
@RequiredArgsConstructor
final class BrowserZoomRenderer {
    private final BrowserThread thread;

    void render(double factor) {
        if (thread.isReady()) {
            thread.dispatch(() -> apply(factor));
        }
    }

    private void apply(double factor) {
        var webview = thread.getWebview();

        if (SystemUtils.isWindows()) {
            webview.windows().setZoomFactor(factor);
        } else {
            webview.eval(String.format(Locale.ROOT, "document.documentElement.style.zoom='%.4f';", factor));
        }
    }
}
