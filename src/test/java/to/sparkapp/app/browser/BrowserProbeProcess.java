package to.sparkapp.app.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Runs a probe class in a fresh JVM and waits until its browser processes have released the profile. */
final class BrowserProbeProcess {
    private final Class<?> probe;
    private final Path log;

    BrowserProbeProcess(Class<?> probe, Path log) {
        this.probe = probe;
        this.log = log;
    }

    /** An empty value removes the variable. Returns what the probe printed. */
    String run(Map<String, String> environment, List<String> options, String... arguments) throws Exception {
        var process = start(environment, options, arguments);
        var descendants = new HashSet<ProcessHandle>();

        try {
            var deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25);

            while (process.isAlive() && System.nanoTime() < deadline) {
                process.descendants().forEach(descendants::add);
                process.waitFor(25, TimeUnit.MILLISECONDS);
            }

            assertTrue(process.waitFor(25, TimeUnit.SECONDS), "The probe must exit");
            assertFalse(descendants.isEmpty(), "The probe must observe its browser processes");
            var output = Files.readString(log);
            assertEquals(0, process.exitValue(), output);

            for (var child : descendants) {
                if (child.isAlive()) {
                    child.onExit().get(10, TimeUnit.SECONDS);
                }
            }

            assertTrue(descendants.stream().noneMatch(ProcessHandle::isAlive), "No browser process may bridge visits");

            return output;
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    private Process start(Map<String, String> environment, List<String> options, String... arguments)
            throws Exception {
        var command = new ArrayList<String>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java.exe").toString());
        command.add("-Dspark.nativeTests=true");
        command.addAll(options);
        command.addAll(List.of("-cp", System.getProperty("spark.testRuntimeClasspath"), probe.getName()));
        command.addAll(List.of(arguments));

        var builder = new ProcessBuilder(command);

        environment.forEach((name, value) -> {
            if (value.isEmpty()) {
                builder.environment().remove(name);
            } else {
                builder.environment().put(name, value);
            }
        });

        return builder.redirectErrorStream(true).redirectOutput(log.toFile()).start();
    }
}
