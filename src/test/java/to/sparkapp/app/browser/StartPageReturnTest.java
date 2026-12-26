package to.sparkapp.app.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(20)
class StartPageReturnTest {
    private static final Duration DELAY = Duration.ofMillis(150);
    private static final long PAST_DELAY = 500;

    private final FakePage page = new FakePage();
    private final StartPageReturn startPage = new StartPageReturn(page, DELAY);

    @Test
    void aPageOutOfSightLongEnoughGoesBackOnce() throws Exception {
        startPage.setEnabled(true);
        startPage.pageHidden();
        startPage.pageHidden();
        Thread.sleep(PAST_DELAY);

        assertEquals(1, page.returns.get());
    }

    @Test
    void aPageStaysUnlessItsSiteAsksForIt() throws Exception {
        startPage.pageHidden();
        Thread.sleep(PAST_DELAY);

        assertEquals(0, page.returns.get());
    }

    @Test
    void aPageShownInTimeStays() throws Exception {
        startPage.setEnabled(true);
        startPage.pageHidden();
        startPage.pageShown();
        Thread.sleep(PAST_DELAY);

        assertEquals(0, page.returns.get());
    }

    @Test
    void aPageShownWhileItIsCheckedStays() throws Exception {
        page.unsentText = new CompletableFuture<>();
        startPage.setEnabled(true);
        startPage.pageHidden();
        Thread.sleep(PAST_DELAY);
        startPage.pageShown();
        page.unsentText.complete(false);

        assertEquals(0, page.returns.get());
    }

    @Test
    void aPageInUseOrWithADraftOrWithoutAnAnswerStays() throws Exception {
        startPage.setEnabled(true);

        page.canLeave = false;
        startPage.pageHidden();
        Thread.sleep(PAST_DELAY);

        page.canLeave = true;
        page.unsentText = CompletableFuture.completedFuture(true);
        startPage.pageHidden();
        Thread.sleep(PAST_DELAY);

        page.unsentText = CompletableFuture.failedFuture(new IllegalStateException("No answer"));
        startPage.pageHidden();
        Thread.sleep(PAST_DELAY);

        assertEquals(0, page.returns.get());
    }

    @Test
    void turningTheSettingOnCountsForAPageAlreadyHidden() throws Exception {
        startPage.pageHidden();
        startPage.setEnabled(true);
        Thread.sleep(PAST_DELAY);

        assertEquals(1, page.returns.get());
    }

    private static final class FakePage implements StartPageReturn.Page {
        private final AtomicInteger returns = new AtomicInteger();
        private volatile boolean canLeave = true;
        private volatile CompletableFuture<Boolean> unsentText = CompletableFuture.completedFuture(false);

        @Override
        public boolean canLeave() {
            return canLeave;
        }

        @Override
        public CompletableFuture<Boolean> hasUnsentText() {
            return unsentText;
        }

        @Override
        public void openStartPage() {
            returns.incrementAndGet();
        }
    }
}
