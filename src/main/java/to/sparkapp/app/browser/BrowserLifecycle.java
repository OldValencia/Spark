package to.sparkapp.app.browser;

/** What the owner of a {@link BrowserThread} does at each stage of a browser's life, on the browser thread. */
interface BrowserLifecycle {
    /** Before the native browser is created. */
    void starting();

    /** The browser exists but has not loaded a page yet. */
    void created(Webview webview);

    /** The browser accepts tasks; those that waited for it have not run yet. */
    void ready();

    /** The tasks that waited for the browser have run. */
    void published();

    /** The browser could not start or stopped with an error. */
    void failed();

    /** The browser has stopped and is about to be destroyed. */
    void finishing();

    /** The browser is destroyed. Called under the thread's lock, so it must not wait for anything. */
    void finished();

    /** The address a browser restarted after a failure opens. */
    String restartUrl();
}
