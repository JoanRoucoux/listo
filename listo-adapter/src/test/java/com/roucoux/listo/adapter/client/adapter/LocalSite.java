package com.roucoux.listo.adapter.client.adapter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.zip.GZIPOutputStream;
import javax.net.ssl.SSLContext;

final class LocalSite implements AutoCloseable {

    interface Answer {

        void write(String path, OutputStream out) throws IOException, InterruptedException;
    }

    final List<String> requests = new CopyOnWriteArrayList<>();
    private final ServerSocket server;
    private final Thread accepting;

    LocalSite(Answer answer) throws IOException {
        this(new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1")), answer);
    }

    LocalSite(SSLContext tls, Answer answer) throws IOException {
        this(tls.getServerSocketFactory().createServerSocket(0, 50, InetAddress.getByName("127.0.0.1")), answer);
    }

    private LocalSite(ServerSocket server, Answer answer) {
        this.server = server;
        this.accepting = Thread.ofVirtual().start(() -> {
            while (!server.isClosed()) {
                try {
                    Socket socket = server.accept();
                    Thread.ofVirtual().start(() -> serve(socket, answer));
                } catch (IOException closed) {
                    return;
                }
            }
        });
    }

    int port() {
        return server.getLocalPort();
    }

    String url(String host, String path) {
        return "http://" + host + ":" + port() + path;
    }

    private void serve(Socket socket, Answer answer) {
        try (socket) {
            String head = head(socket.getInputStream());
            requests.add(head);
            answer.write(head.split(" ")[1], socket.getOutputStream());
            socket.getOutputStream().flush();
        } catch (IOException gone) {
            requests.add("gone");
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
    }

    private static String head(InputStream in) throws IOException {
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        while (!head.toString(StandardCharsets.US_ASCII).endsWith("\r\n\r\n")) {
            int read = in.read();
            if (read < 0) {
                throw new IOException("closed");
            }
            head.write(read);
        }
        return head.toString(StandardCharsets.US_ASCII);
    }

    static void send(OutputStream out, String head, byte[] body) throws IOException {
        out.write((head.replace("\n", "\r\n") + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        out.write(body);
    }

    static void html(OutputStream out, String html) throws IOException {
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        send(out, "HTTP/1.1 200 OK\nContent-Type: text/html; charset=utf-8\nContent-Length: " + body.length, body);
    }

    static byte[] gzip(byte[] body) throws IOException {
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (GZIPOutputStream zip = new GZIPOutputStream(compressed)) {
            zip.write(body);
        }
        return compressed.toByteArray();
    }

    @Override
    public void close() throws IOException {
        server.close();
        accepting.interrupt();
    }
}
