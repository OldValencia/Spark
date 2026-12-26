package to.sparkapp.app.utils;

import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** A program to start once Spark has quit: an installer, or Spark itself. */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AfterExit {
    private static final AtomicReference<List<String>> COMMAND = new AtomicReference<>();

    public static void start(List<String> command) {
        COMMAND.set(List.copyOf(command));
    }

    /** Whether Spark can start itself again; a development run has no program of its own. */
    public static boolean canRestartSpark() {
        return sparkProgram() != null;
    }

    public static void restartSpark() {
        start(List.of(sparkProgram()));
    }

    /** Starts the program. Called at the very end, when another Spark may already take over. */
    public static void run() {
        var command = COMMAND.getAndSet(null);

        if (command == null) {
            return;
        }

        try {
            new ProcessBuilder(command).redirectOutput(Redirect.DISCARD).redirectError(Redirect.DISCARD).start();
        } catch (IOException failure) {
            log.error("Could not start {} after quitting", command.getFirst(), failure);
        }
    }

    private static String sparkProgram() {
        return System.getProperty("jpackage.app-path");
    }
}
