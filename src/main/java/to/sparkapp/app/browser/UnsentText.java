package to.sparkapp.app.browser;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import com.fasterxml.jackson.databind.JsonNode;
import com.sun.jna.Pointer;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Finds text in the fields of a page. Any text counts, even text the page filled in itself: frameworks such as React
 * make the two look the same, and keeping a page is safer than losing a draft.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class UnsentText {
    private static final String SCRIPT = """
            (() => {
              const typed = 'textarea, [contenteditable]:not([contenteditable="false" i]), input:not([type]), '
                + ['text', 'search', 'email', 'url', 'tel', 'number', 'password']
                    .map(type => `input[type="${type}" i]`).join(', ');
              const shown = field => field.getClientRects().length > 0 && !field.disabled && !field.readOnly;
              const text = field => (field.isContentEditable ? field.innerText : field.value) || '';
              const search = root => [...root.querySelectorAll('*')].some(element =>
                (element.matches(typed) && shown(element) && text(element).trim() !== '')
                || (element.shadowRoot && search(element.shadowRoot)));
              return search(document);
            })()""";

    /** Checks the page shown by a WebView2 core, on its owning thread. */
    static CompletableFuture<Boolean> find(Pointer core) {
        var parameters = Map.of("expression", SCRIPT, "returnByValue", true);

        return new BrowserDevTools(core).send("Runtime.evaluate", parameters).thenApply(UnsentText::from);
    }

    private static boolean from(JsonNode evaluation) {
        var value = evaluation.path("result").path("value");

        if (!value.isBoolean()) {
            throw new IllegalStateException("The page did not answer");
        }

        return value.booleanValue();
    }
}
