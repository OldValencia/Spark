package to.sparkapp.app.support;

import java.awt.EventQueue;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import javax.swing.JFrame;

import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.DWORD;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinUser.INPUT;

/**
 * Two overlapping windows, A and B, that belong to another process, as the apps under Spark do. The process ends when
 * this object is closed or the test JVM goes away.
 */
public final class OtherAppWindows implements AutoCloseable {
    private static final DWORD GW_HWNDNEXT = new DWORD(2);
    private static final long TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final Process process;
    private final HWND windowA;
    private final HWND windowB;

    public OtherAppWindows() throws Exception {
        var suffix = " " + System.nanoTime();
        var java = Path.of(System.getProperty("java.home"), "bin", "java.exe").toString();
        process = new ProcessBuilder(java, "-cp", System.getProperty("spark.testRuntimeClasspath"),
                OtherAppWindows.class.getName(), "Other app A" + suffix, "Other app B" + suffix)
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start();
        windowA = find("Other app A" + suffix);
        windowB = find("Other app B" + suffix);
    }

    /** Runs in the other process. */
    public static void main(String[] titles) throws IOException {
        EventQueue.invokeLater(() -> {
            for (var title : titles) {
                var frame = new JFrame(title);
                frame.setBounds(200, 200, 400, 300);
                // A window that activates itself late would change the order in the middle of a test.
                frame.setAutoRequestFocus(false);
                frame.setVisible(true);
            }
        });

        while (System.in.read() >= 0) {
            // Waits until the test closes the stream.
        }

        System.exit(0);
    }

    public HWND a() {
        return windowA;
    }

    public HWND b() {
        return windowB;
    }

    /** Switches to a window as a click on it would. Windows may refuse at first, so it asks again. */
    public static void switchTo(HWND window) throws InterruptedException {
        var deadline = System.nanoTime() + TIMEOUT_NANOS;

        while (!window.equals(User32.INSTANCE.GetForegroundWindow())) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("Windows did not switch to the window");
            }

            allowForegroundChange();
            User32.INSTANCE.SetForegroundWindow(window);
            Thread.sleep(50);
        }
    }

    /** An empty input event: Windows lets only the process with the latest input change the foreground window. */
    public static void allowForegroundChange() {
        var input = new INPUT();
        input.type = new DWORD(INPUT.INPUT_MOUSE);
        input.input.setType("mi");
        User32.INSTANCE.SendInput(new DWORD(1), (INPUT[]) input.toArray(1), input.size());
    }

    public static void awaitForeground(HWND window) throws InterruptedException {
        var deadline = System.nanoTime() + TIMEOUT_NANOS;

        while (!window.equals(User32.INSTANCE.GetForegroundWindow())) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("The window did not come to the foreground");
            }

            Thread.sleep(20);
        }
    }

    public static boolean isAbove(HWND upper, HWND lower) {
        var window = User32.INSTANCE.GetWindow(upper, GW_HWNDNEXT);

        while (window != null) {
            if (window.equals(lower)) {
                return true;
            }

            window = User32.INSTANCE.GetWindow(window, GW_HWNDNEXT);
        }

        return false;
    }

    private static HWND find(String title) throws InterruptedException {
        var deadline = System.nanoTime() + TIMEOUT_NANOS;

        while (System.nanoTime() < deadline) {
            var window = User32.INSTANCE.FindWindow(null, title);

            if (window != null && User32.INSTANCE.IsWindowVisible(window)) {
                return window;
            }

            Thread.sleep(20);
        }

        throw new AssertionError("The other app did not open its windows");
    }

    @Override
    public void close() throws Exception {
        process.getOutputStream().close();

        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroyForcibly();
        }
    }
}
