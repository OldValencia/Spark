package to.sparkapp.app.browser;

/** Opens a page in a fresh JVM and prints what the profile already remembered about it. */
public final class BrowserProfileProbe {
    public static void main(String[] args) throws Exception {
        if (!Boolean.getBoolean("spark.nativeTests") || !System.getProperty("user.home").contains("native-tests")) {
            throw new IllegalStateException("An isolated home folder is required");
        }

        try (var browser = new WindowsBrowserTest.Harness()) {
            browser.load(args[0]);
            browser.eval("window.probe(window.remembered)");
            System.out.println("REMEMBERED " + browser.message());
        }
    }
}
