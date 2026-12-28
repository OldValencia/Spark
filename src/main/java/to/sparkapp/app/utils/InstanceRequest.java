package to.sparkapp.app.utils;

import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import lombok.RequiredArgsConstructor;

/** Something another process may ask of this Spark. Asked while Spark still starts, it waits for its handler. */
@RequiredArgsConstructor
final class InstanceRequest {
    private final Executor executor;
    private final AtomicReference<Runnable> handler = new AtomicReference<>();
    private final AtomicBoolean pending = new AtomicBoolean();

    void setHandler(Runnable callback) {
        handler.set(callback);
        deliver();
    }

    void arrived() {
        pending.set(true);
        deliver();
    }

    private void deliver() {
        var callback = handler.get();

        if (callback != null && pending.getAndSet(false)) {
            executor.execute(callback);
        }
    }
}
