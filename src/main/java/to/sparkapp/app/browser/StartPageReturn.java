package to.sparkapp.app.browser;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import lombok.extern.slf4j.Slf4j;

/**
 * Takes a site back to its start page once its page has been out of sight for a while, if the site is set to do so.
 * A page that may hold unsent text or is in use stays, because leaving it could lose something.
 */
@Slf4j
final class StartPageReturn {
    static final Duration DELAY = Duration.ofHours(1);

    private final Page page;
    private final Duration delay;
    /** Changes whenever the page is hidden or shown, so a check left from an earlier time out of sight does nothing. */
    private final AtomicLong visit = new AtomicLong();
    private volatile boolean enabled;
    private volatile boolean hidden;

    StartPageReturn(Page page) {
        this(page, DELAY);
    }

    StartPageReturn(Page page, Duration delay) {
        this.page = page;
        this.delay = delay;
    }

    void setEnabled(boolean value) {
        enabled = value;

        if (hidden) {
            scheduleCheck();
        }
    }

    void pageHidden() {
        hidden = true;
        scheduleCheck();
    }

    void pageShown() {
        hidden = false;
        visit.incrementAndGet();
    }

    private void scheduleCheck() {
        var current = visit.incrementAndGet();

        if (enabled) {
            CompletableFuture.delayedExecutor(delay.toMillis(), TimeUnit.MILLISECONDS).execute(() -> check(current));
        }
    }

    private void check(long scheduledVisit) {
        if (!isDue(scheduledVisit)) {
            return;
        }

        page.hasUnsentText().whenComplete((unsentText, error) -> {
            if (error != null) {
                log.warn("Could not check the page for unsent text, so it stays: {}", error.getMessage());
            } else if (!unsentText && isDue(scheduledVisit)) {
                page.openStartPage();
            }
        });
    }

    private boolean isDue(long scheduledVisit) {
        return enabled && hidden && visit.get() == scheduledVisit && page.canLeave();
    }

    interface Page {
        /** Whether the page is away from the start page and nothing on it, such as sound, is in use. */
        boolean canLeave();

        CompletableFuture<Boolean> hasUnsentText();

        void openStartPage();
    }
}
