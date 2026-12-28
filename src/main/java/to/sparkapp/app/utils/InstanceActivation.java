package to.sparkapp.app.utils;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Executor;

import lombok.extern.slf4j.Slf4j;

/** Lets a second Spark process bring the running one to the front, or ask it to quit. */
@Slf4j
final class InstanceActivation implements AutoCloseable {
    private static final String HANDSHAKE = "SPARK-INSTANCE";
    private static final String QUIT = "QUIT";
    private static final int HANDSHAKE_TIMEOUT_MS = 700;

    private final File portFile;
    private final InstanceRequest activation;
    private final InstanceRequest quitting;
    private ServerSocket serverSocket;

    /** @param executor runs the callbacks */
    InstanceActivation(File portFile, Executor executor) {
        this.portFile = portFile;
        this.activation = new InstanceRequest(executor);
        this.quitting = new InstanceRequest(executor);
    }

    void setOnActivate(Runnable callback) {
        activation.setHandler(callback);
    }

    void setOnQuit(Runnable callback) {
        quitting.setHandler(callback);
    }

    void start() throws IOException {
        serverSocket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        writePort(serverSocket.getLocalPort());
        startListenerThread();
    }

    @Override
    public void close() throws IOException {
        if (serverSocket != null && !serverSocket.isClosed()) {
            serverSocket.close();
        }
    }

    private void startListenerThread() {
        var listeningSocket = serverSocket;
        var thread = new Thread(() -> {
            while (!listeningSocket.isClosed()) {
                try (var client = listeningSocket.accept()) {
                    writeLine(client, HANDSHAKE);

                    if (QUIT.equals(readRequest(client))) {
                        quitting.arrived();
                    } else {
                        activation.arrived();
                    }
                } catch (IOException ignored) {
                }
            }
        }, "single-instance-listener");
        thread.setDaemon(true);
        thread.start();
    }

    /** A process that only wants Spark in front says nothing and hangs up, as those before 0.4.4 always do. */
    private static String readRequest(Socket client) {
        try {
            client.setSoTimeout(HANDSHAKE_TIMEOUT_MS);

            return readLine(client);
        } catch (IOException silent) {
            return null;
        }
    }

    boolean signalExistingInstance(int port) {
        return send(port, null);
    }

    boolean askToQuit(int port) {
        return send(port, QUIT);
    }

    private static boolean send(int port, String request) {
        try (var socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), HANDSHAKE_TIMEOUT_MS);
            socket.setSoTimeout(HANDSHAKE_TIMEOUT_MS);

            if (!HANDSHAKE.equals(readLine(socket))) {
                log.warn("Port {} is taken by another application", port);

                return false;
            }

            if (request != null) {
                writeLine(socket, request);
            }

            log.info("Another instance is running — asked it to {}", request == null ? "come to front" : request);

            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static String readLine(Socket socket) throws IOException {
        return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)).readLine();
    }

    private static void writeLine(Socket socket, String line) throws IOException {
        socket.getOutputStream().write((line + "\n").getBytes(StandardCharsets.UTF_8));
        socket.getOutputStream().flush();
    }

    int readPort() {
        try {
            if (portFile.exists()) {
                String content = Files.readString(portFile.toPath()).trim();

                return Integer.parseInt(content);
            }
        } catch (Exception ignored) {
        }

        return -1;
    }

    private void writePort(int port) {
        try {
            Files.writeString(portFile.toPath(), String.valueOf(port));
        } catch (Exception e) {
            log.warn("Could not write port file", e);
        }
    }
}
