package to.sparkapp.app.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static to.sparkapp.app.browser.InlineBrowserPagesTest.call;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Tag("native")
@Timeout(40)
class UnsentTextTest {
    @Test
    void findsTextInTheFieldsOfAPage() throws Exception {
        var pages = new LinkedHashMap<String, Boolean>();
        pages.put("<p>An answer</p><textarea placeholder='Ask'></textarea><input>", false);
        pages.put("<div contenteditable='true'><p><br></p></div>", false);
        pages.put("<input type='hidden' value='token'><input type='checkbox' value='on'>", false);
        pages.put("<textarea style='display:none'>state</textarea>", false);
        pages.put("<textarea>draft</textarea>", true);
        pages.put("<input type='search' value='draft'>", true);
        pages.put("<div contenteditable='true'><p>draft</p></div>", true);
        pages.put("<div><template shadowrootmode='open'><textarea>draft</textarea></template></div>", true);

        try (var browser = new WindowsBrowserTest.Harness()) {
            for (var page : pages.entrySet()) {
                browser.load("data:text/html," + URLEncoder.encode(page.getKey(), StandardCharsets.UTF_8)
                        .replace("+", "%20"));
                var found = call(browser, view -> UnsentText.find(view.windows().activeContext().getCore()))
                        .get(10, TimeUnit.SECONDS);

                assertEquals(page.getValue(), found, page.getKey());
            }
        }
    }
}
