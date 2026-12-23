package com.roucoux.listo.adapter.client.adapter;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

public class PageFetcher {

    private static final int MAX_REDIRECTS = 3;

    private static final int MAX_HEAD_BYTES = 32 * 1024;

    private static final Set<Integer> REDIRECTS = Set.of(301, 302, 303, 307, 308);

    private static final Set<String> HTML = Set.of("text/html", "application/xhtml+xml");

    private static final Pattern STATUS = Pattern.compile("HTTP/1\\.[01] (\\d{3})(?: .*)?");

    private static final Pattern CHARSET =
            Pattern.compile("charset\\s*+=\\s*+[\"']?+([A-Za-z0-9._:-]++)", Pattern.CASE_INSENSITIVE);

    private final TargetRule targets;
    private final HostResolver resolver;
    private final SSLSocketFactory tls;
    private final Duration connectTimeout;
    private final Duration overallTimeout;
    private final int maxBytes;

    public PageFetcher(
            TargetRule targets,
            HostResolver resolver,
            SSLSocketFactory tls,
            Duration connectTimeout,
            Duration overallTimeout,
            int maxBytes) {
        this.targets = targets;
        this.resolver = resolver;
        this.tls = tls;
        this.connectTimeout = connectTimeout;
        this.overallTimeout = overallTimeout;
        this.maxBytes = maxBytes;
    }

    public record Page(URI address, String html, long deadline) {}

    private record Response(int status, Map<String, String> headers, byte[] body) {}

    public Page fetch(String url) throws IOException {
        long deadline = System.nanoTime() + overallTimeout.toNanos();
        URI target = checked(parsed(url));
        for (int redirects = 0; redirects <= MAX_REDIRECTS; redirects++) {
            Response response = exchange(target, deadline);
            if (response.status() == 200) {
                return new Page(target, text(response), deadline);
            }
            String location = response.headers().get("location");
            if (!REDIRECTS.contains(response.status()) || location == null) {
                throw refused();
            }
            target = checked(target.resolve(parsed(location)));
        }
        throw refused();
    }

    private static URI parsed(String url) throws IOException {
        try {
            String encoded = url.strip().replace(" ", "%20").replace("|", "%7C");
            return new URI(new URI(encoded).toASCIIString());
        } catch (URISyntaxException malformed) {
            throw refused();
        }
    }

    private URI checked(URI uri) throws IOException {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String authority = uri.getRawAuthority();
        String host = uri.getHost();
        if (!(scheme.equals("http") || scheme.equals("https"))
                || authority == null
                || authority.indexOf('@') >= 0
                || host == null
                || host.indexOf('%') >= 0
                || !targets.allowsPort(scheme, port(uri))) {
            throw refused();
        }
        if (!uri.getRawPath().isEmpty()) {
            return uri;
        }
        String query = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
        return URI.create(scheme + "://" + authority + "/" + query);
    }

    private static boolean secure(URI uri) {
        return uri.getScheme().equalsIgnoreCase("https");
    }

    private static int port(URI uri) {
        if (uri.getPort() != -1) {
            return uri.getPort();
        }
        return secure(uri) ? 443 : 80;
    }

    private Response exchange(URI uri, long deadline) throws IOException {
        String host = uri.getHost().replace("[", "").replace("]", "");
        try (Socket plain = connected(addresses(host, deadline), port(uri), deadline)) {
            Thread watchdog = closingAt(plain, deadline);
            try {
                Socket socket = secure(uri) ? secured(plain, host, port(uri)) : plain;
                socket.getOutputStream().write(request(uri));
                socket.getOutputStream().flush();
                return read(new BufferedInputStream(socket.getInputStream()));
            } finally {
                watchdog.interrupt();
            }
        }
    }

    private InetAddress[] addresses(String host, long deadline) throws IOException {
        FutureTask<InetAddress[]> lookup = new FutureTask<>(() -> resolver.resolve(host));
        Thread.ofVirtual().start(lookup);
        InetAddress[] found;
        try {
            found = lookup.get(remaining(deadline), TimeUnit.NANOSECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw refused();
        } catch (ExecutionException | TimeoutException unknown) {
            throw refused();
        }
        if (found.length == 0) {
            throw refused();
        }
        for (InetAddress address : found) {
            if (!targets.allows(address)) {
                throw refused();
            }
        }
        return found;
    }

    private Socket connected(InetAddress[] addresses, int port, long deadline) throws IOException {
        for (InetAddress address : addresses) {
            Socket socket = new Socket(Proxy.NO_PROXY);
            try {
                long wait = Math.min(connectTimeout.toNanos(), remaining(deadline));
                socket.connect(
                        new InetSocketAddress(address, port),
                        Math.toIntExact(Math.max(1, TimeUnit.NANOSECONDS.toMillis(wait))));
                return socket;
            } catch (IOException unreachable) {
                socket.close();
            }
        }
        throw refused();
    }

    private static Thread closingAt(Socket socket, long deadline) throws IOException {
        long left = remaining(deadline);
        return Thread.ofVirtual().start(() -> {
            try {
                TimeUnit.NANOSECONDS.sleep(left);
                socket.close();
            } catch (InterruptedException | IOException over) {
                Thread.currentThread().interrupt();
            }
        });
    }

    private Socket secured(Socket plain, String host, int port) throws IOException {
        SSLSocket socket = (SSLSocket) tls.createSocket(plain, host, port, true);
        SSLParameters parameters = socket.getSSLParameters();
        parameters.setEndpointIdentificationAlgorithm("HTTPS");
        socket.setSSLParameters(parameters);
        socket.startHandshake();
        return socket;
    }

    private static byte[] request(URI uri) {
        String path = uri.getRawPath();
        String query = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
        String host = uri.getPort() == -1 ? uri.getHost() : uri.getHost() + ":" + uri.getPort();
        return ("GET " + path + query + " HTTP/1.1\r\n"
                        + "Host: " + host + "\r\n"
                        + "User-Agent: Mozilla/5.0 (compatible; Listo/1.0)\r\n"
                        + "Accept: text/html,application/xhtml+xml\r\n"
                        + "Accept-Language: fr\r\n"
                        + "Accept-Encoding: gzip\r\n"
                        + "Connection: close\r\n\r\n")
                .getBytes(StandardCharsets.US_ASCII);
    }

    private Response read(InputStream in) throws IOException {
        int[] budget = {MAX_HEAD_BYTES};
        Matcher status = STATUS.matcher(line(in, budget));
        if (!status.matches()) {
            throw refused();
        }
        Map<String, String> headers = new HashMap<>();
        for (String header = line(in, budget); !header.isEmpty(); header = line(in, budget)) {
            int colon = header.indexOf(':');
            if (colon <= 0) {
                throw refused();
            }
            headers.putIfAbsent(
                    header.substring(0, colon).strip().toLowerCase(Locale.ROOT),
                    header.substring(colon + 1).strip());
        }
        int code = Integer.parseInt(status.group(1));
        if (code != 200) {
            return new Response(code, headers, new byte[0]);
        }
        String type = headers.getOrDefault("content-type", "");
        if (!HTML.contains(type.split(";", 2)[0].strip().toLowerCase(Locale.ROOT))) {
            throw refused();
        }
        return new Response(code, headers, decoded(headers, body(in, headers)));
    }

    private static String line(InputStream in, int[] budget) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        for (int read = in.read(); read != '\n'; read = in.read()) {
            if (read < 0 || --budget[0] < 0) {
                throw refused();
            }
            line.write(read);
        }
        String text = line.toString(StandardCharsets.ISO_8859_1);
        return text.endsWith("\r") ? text.substring(0, text.length() - 1) : text;
    }

    private byte[] body(InputStream in, Map<String, String> headers) throws IOException {
        String transfer = headers.get("transfer-encoding");
        if (transfer != null) {
            if (!transfer.equalsIgnoreCase("chunked")) {
                throw refused();
            }
            return chunked(in);
        }
        String length = headers.get("content-length");
        if (length == null) {
            return limited(in);
        }
        int expected = number(length, 10);
        byte[] body = in.readNBytes(expected);
        if (body.length != expected) {
            throw refused();
        }
        return body;
    }

    private byte[] chunked(InputStream in) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        int[] budget = {maxBytes};
        while (true) {
            int size = number(line(in, budget).split(";", 2)[0].strip(), 16);
            if (size == 0) {
                return body.toByteArray();
            }
            if (size > maxBytes - body.size()) {
                throw refused();
            }
            byte[] chunk = in.readNBytes(size);
            if (chunk.length != size || !line(in, budget).isEmpty()) {
                throw refused();
            }
            body.write(chunk);
        }
    }

    private int number(String written, int radix) throws IOException {
        try {
            int value = Integer.parseInt(written, radix);
            if (value < 0 || value > maxBytes) {
                throw refused();
            }
            return value;
        } catch (NumberFormatException unreadable) {
            throw refused();
        }
    }

    private byte[] limited(InputStream in) throws IOException {
        byte[] body = in.readNBytes(maxBytes + 1);
        if (body.length > maxBytes) {
            throw refused();
        }
        return body;
    }

    private byte[] decoded(Map<String, String> headers, byte[] body) throws IOException {
        String encoding = headers.getOrDefault("content-encoding", "identity").toLowerCase(Locale.ROOT);
        return switch (encoding) {
            case "identity" -> body;
            case "gzip", "x-gzip" -> limited(new GZIPInputStream(new ByteArrayInputStream(body)));
            default -> throw refused();
        };
    }

    private static String text(Response response) {
        Charset charset = charset(response.headers().get("content-type"))
                .or(() -> charset(new String(
                        response.body(), 0, Math.min(2048, response.body().length), StandardCharsets.ISO_8859_1)))
                .orElse(StandardCharsets.UTF_8);
        return new String(response.body(), charset);
    }

    private static Optional<Charset> charset(String declaration) {
        Matcher found = CHARSET.matcher(declaration);
        if (!found.find()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Charset.forName(found.group(1)));
        } catch (IllegalArgumentException unknown) {
            return Optional.empty();
        }
    }

    private static long remaining(long deadline) throws IOException {
        long left = deadline - System.nanoTime();
        if (left <= 0) {
            throw refused();
        }
        return left;
    }

    private static IOException refused() {
        return new IOException("The page is refused");
    }
}
