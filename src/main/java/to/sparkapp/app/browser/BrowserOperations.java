package to.sparkapp.app.browser;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import com.sun.jna.Pointer;

import lombok.RequiredArgsConstructor;
import to.sparkapp.app.utils.SystemUtils;

/** Runs COM operations on the browser thread against the visible page's core object. */
@RequiredArgsConstructor
final class BrowserOperations {
    private final BrowserThread thread;

    <T> CompletableFuture<T> run(Function<Pointer, CompletableFuture<T>> operation, int timeoutSeconds) {
        if (!SystemUtils.isWindows() || thread.isDisposed()) {
            return CompletableFuture.failedFuture(new IllegalStateException("Extensions require an active Windows browser"));
        }

        var result = new CompletableFuture<T>();
        thread.dispatch(() -> {
            try {
                var core = thread.getWebview().windows().activeContext().getCore();
                operation.apply(core).whenComplete((value, error) -> {
                    if (error == null) {
                        result.complete(value);
                    } else {
                        result.completeExceptionally(error);
                    }
                });
            } catch (Exception error) {
                result.completeExceptionally(error);
            }
        });

        return result.orTimeout(timeoutSeconds, TimeUnit.SECONDS);
    }
}
