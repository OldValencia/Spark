package to.sparkapp.app.browser;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicBoolean;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Owns one native browser and the thread it lives on: starts it, runs tasks on it, restarts it after a failure and
 * closes it. Tasks sent before the browser is ready wait for it.
 */
@Slf4j
@RequiredArgsConstructor
final class BrowserThread {
    private final BrowserLifecycle lifecycle;

    @Getter
    private volatile Webview webview;

    private final AtomicBoolean ready = new AtomicBoolean(false);
    private final AtomicBoolean disposed = new AtomicBoolean(false);
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Queue<Runnable> pending = new ArrayDeque<>();

    private volatile boolean restartRequested;
    private Runnable shutdownCallback;

    boolean isReady() {
        return ready.get();
    }

    boolean isDisposed() {
        return disposed.get();
    }

    /** Whether the browser is starting, open or closing. */
    boolean isRunning() {
        return running.get();
    }

    synchronized void start(String initialUrl) {
        if (disposed.get() || !running.compareAndSet(false, true)) {
            return;
        }

        Thread.ofPlatform().daemon().name("spark-webview-thread-" + System.currentTimeMillis())
                .start(() -> run(initialUrl));
    }

    /** Starts again after the browser has stopped, without the tasks meant for the previous one. */
    void startAfresh(String initialUrl) {
        synchronized (this) {
            pending.clear();
        }

        start(initialUrl);
    }

    /** Replaces the browser with a new one. Must be called on the browser thread. */
    void restart() {
        restartRequested = true;
        webview.close();
    }

    private void run(String initialUrl) {
        try {
            create(initialUrl);
            webview.dispatch(this::publish);
            webview.run();
        } catch (Throwable failure) {
            log.error("The browser thread encountered an error", failure);
            lifecycle.failed();
        } finally {
            finish();
        }
    }

    private void create(String initialUrl) {
        ready.set(false);
        lifecycle.starting();

        // The embedded creation path treats the host as its own window. Creating a
        // standalone browser before reparenting keeps native geometry calls off the host.
        webview = new Webview(false);
        lifecycle.created(webview);

        var url = initialUrl != null ? initialUrl : "about:blank";
        synchronized (this) {
            if (pending.isEmpty()) {
                webview.loadURL(url);
            }
        }
    }

    private void publish() {
        synchronized (this) {
            if (disposed.get()) {
                webview.close();

                return;
            }

            ready.set(true);
        }

        lifecycle.ready();

        Runnable task;
        while ((task = pollPending()) != null) {
            task.run();
        }

        lifecycle.published();
    }

    private void finish() {
        lifecycle.finishing();
        destroy(webview);

        Runnable complete;
        synchronized (this) {
            ready.set(false);
            lifecycle.finished();
            webview = null;
            running.set(false);
            complete = shutdownCallback;
            shutdownCallback = null;
        }

        if (complete != null) {
            complete.run();
        }

        if (restartRequested && !disposed.get()) {
            restartRequested = false;
            start(lifecycle.restartUrl());
        }
    }

    private static void destroy(Webview active) {
        try {
            if (active != null) {
                active.destroy();
            }
        } catch (Throwable failure) {
            log.error("Could not dispose the native browser", failure);
        }
    }

    private synchronized Runnable pollPending() {
        return pending.poll();
    }

    /** Runs a task on the browser thread, now or once the browser is ready. */
    synchronized void dispatch(Runnable action) {
        if (disposed.get()) {
            return;
        }

        var active = webview;

        if (!ready.get() || active == null) {
            pending.add(action);

            return;
        }

        active.dispatch(() -> {
            if (!disposed.get() && active == webview) {
                try {
                    action.run();
                } catch (Exception failure) {
                    log.error("Browser task failed", failure);
                }
            }
        });
    }

    /** Runs a script in the open page; a script sent before the browser is ready is dropped. */
    void eval(String js) {
        var active = webview;

        if (active == null || !ready.get()) {
            return;
        }

        active.dispatch(() -> {
            if (!disposed.get() && active == webview) {
                active.eval(js);
            }
        });
    }

    /**
     * Closes the browser for good.
     *
     * @param beforeClosing runs once, on the first call
     * @param onComplete    runs after the browser has closed, for each call
     */
    synchronized void shutdown(Runnable beforeClosing, Runnable onComplete) {
        if (disposed.getAndSet(true)) {
            completeAfterShutdown(onComplete);

            return;
        }

        pending.clear();
        beforeClosing.run();

        if (!running.get()) {
            onComplete.run();

            return;
        }

        shutdownCallback = onComplete;

        var active = webview;

        // A browser still starting checks disposed before it is published, and closes itself.
        if (active != null && ready.get()) {
            active.dispatch(active::close);
        }
    }

    private void completeAfterShutdown(Runnable onComplete) {
        if (!running.get()) {
            onComplete.run();

            return;
        }

        var previous = shutdownCallback;
        shutdownCallback = () -> {
            try {
                if (previous != null) {
                    previous.run();
                }
            } finally {
                onComplete.run();
            }
        };
    }
}
