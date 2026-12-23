package com.roucoux.listo.adapter.client.adapter;

import static com.roucoux.listo.adapter.client.adapter.LocalSite.gzip;
import static com.roucoux.listo.adapter.client.adapter.LocalSite.html;
import static com.roucoux.listo.adapter.client.adapter.LocalSite.send;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PageFetcherTest {

    private static final int LIMIT = 10_000;

    private static final Duration OVERALL = Duration.ofSeconds(2);

    private static final SSLSocketFactory DEFAULT_TLS = (SSLSocketFactory) SSLSocketFactory.getDefault();

    private static final TargetRule LOOPBACK_ONLY = new TargetRule() {
        @Override
        public boolean allowsPort(String scheme, int port) {
            return true;
        }

        @Override
        public boolean allows(InetAddress address) {
            return address.isLoopbackAddress();
        }
    };

    private final List<String> resolved = new ArrayList<>();

    private InetAddress[] resolve(String host) throws UnknownHostException {
        resolved.add(host);
        return switch (host) {
            case "recipes.test", "other.test" -> new InetAddress[] {InetAddress.getByName("127.0.0.1")};
            case "internal.test" -> new InetAddress[] {InetAddress.getByName("10.0.0.1")};
            case "both.test" ->
                new InetAddress[] {InetAddress.getByName("127.0.0.1"), InetAddress.getByName("10.0.0.1")};
            case "rebinding.test" ->
                new InetAddress[] {
                    InetAddress.getByName(
                            resolved.stream().filter(host::equals).count() == 1 ? "127.0.0.1" : "10.0.0.1")
                };
            case "empty.test" -> new InetAddress[0];
            default -> {
                if (host.matches("[0-9.]+")) {
                    yield new InetAddress[] {InetAddress.getByName(host)};
                }
                throw new UnknownHostException(host);
            }
        };
    }

    private PageFetcher fetcher(SSLSocketFactory tls) {
        return new PageFetcher(LOOPBACK_ONLY, this::resolve, tls, Duration.ofSeconds(1), OVERALL, LIMIT);
    }

    private PageFetcher fetcher() {
        return fetcher(DEFAULT_TLS);
    }

    private String fetched(LocalSite site) throws IOException {
        return fetcher().fetch(site.url("recipes.test", "/r")).html();
    }

    private void refused(LocalSite.Answer answer) throws IOException {
        try (LocalSite site = new LocalSite(answer)) {
            assertThatThrownBy(() -> fetched(site)).isInstanceOf(IOException.class);
        }
    }

    private static byte[] ascii(String text) {
        return text.getBytes(StandardCharsets.US_ASCII);
    }

    private static final String HTML = "HTTP/1.1 200 OK\nContent-Type: text/html";

    @Test
    void asksForThePageWithoutCookieNorCredentials() throws IOException {
        try (LocalSite site = new LocalSite((path, out) -> html(out, "<p>Crêpes</p>"))) {
            var page = fetcher().fetch("  " + site.url("recipes.test", "/crêpes?q=1#top") + " ");

            assertThat(page.html()).isEqualTo("<p>Crêpes</p>");
            assertThat(site.requests).singleElement().satisfies(request -> {
                assertThat(request)
                        .startsWith("GET /cr%C3%AApes?q=1 HTTP/1.1\r\n")
                        .contains("Host: recipes.test:" + site.port() + "\r\n")
                        .contains("Connection: close")
                        .doesNotContainIgnoringCase("cookie")
                        .doesNotContainIgnoringCase("authorization")
                        .doesNotContain("#");
            });
        }
    }

    @Test
    void asksForTheRootWhenThereIsNoPath() throws IOException {
        try (LocalSite site = new LocalSite((path, out) -> html(out, path))) {
            assertThat(fetcher().fetch(site.url("recipes.test", "")).html()).isEqualTo("/");
        }
    }

    @Test
    void readsChunkedCompressedAndUnboundedBodiesInTheirCharset() throws IOException {
        try (LocalSite chunked = new LocalSite((path, out) -> send(
                        out, HTML + "\nTransfer-Encoding: chunked", ascii("3;x=y\r\nabc\r\n2\r\nde\r\n0\r\n\r\n")));
                LocalSite compressed = new LocalSite(
                        (path, out) -> send(out, HTML + "\nContent-Encoding: gzip", gzip(ascii("zipped"))));
                LocalSite latin = new LocalSite((path, out) -> send(
                        out,
                        "HTTP/1.0 200 OK\nContent-Type: text/html; charset=\"ISO-8859-1\"",
                        "Pâte".getBytes(StandardCharsets.ISO_8859_1)));
                LocalSite declared = new LocalSite((path, out) -> send(
                        out,
                        "HTTP/1.1 200 OK\nContent-Type: application/xhtml+xml",
                        "<meta charset=windows-1252>é".getBytes(StandardCharsets.ISO_8859_1)));
                LocalSite unknown =
                        new LocalSite((path, out) -> send(out, HTML + "; charset=klingon", ascii("plain")))) {
            assertThat(fetched(chunked)).isEqualTo("abcde");
            assertThat(fetched(compressed)).isEqualTo("zipped");
            assertThat(fetched(latin)).isEqualTo("Pâte");
            assertThat(fetched(declared)).endsWith("é");
            assertThat(fetched(unknown)).isEqualTo("plain");
        }
    }

    @Test
    void followsThreeRedirectsAndResolvesEachAgain() throws IOException {
        try (LocalSite site = new LocalSite((path, out) -> {
            int step = Integer.parseInt(path.substring(1));
            if (step < 3) {
                send(out, "HTTP/1.1 30" + (step + 1) + " Moved\nLocation: /" + (step + 1), new byte[0]);
            } else {
                html(out, "arrived");
            }
        })) {
            var page = fetcher().fetch(site.url("recipes.test", "/0"));

            assertThat(page.html()).isEqualTo("arrived");
            assertThat(page.address().getPath()).isEqualTo("/3");
            assertThat(resolved).hasSize(4);
        }
    }

    @Test
    void refusesAFourthRedirect() throws IOException {
        refused((path, out) -> send(out, "HTTP/1.1 302 Found\nLocation: " + path + "x", new byte[0]));
    }

    @Test
    void checksEveryRedirectAgain() throws IOException {
        for (String location : List.of(
                "http://internal.test/admin",
                "//internal.test/admin",
                "http://10.0.0.1/",
                "file:///etc/passwd",
                "ftp://recipes.test/",
                "http://alex:secret@recipes.test/",
                "http://",
                "not an address")) {
            resolved.clear();
            refused((path, out) -> send(out, "HTTP/1.1 302 Found\nLocation: " + location, new byte[0]));
        }
        refused((path, out) -> send(out, "HTTP/1.1 302 Found", new byte[0]));
    }

    @Test
    void refusesAHostWithOneAddressThatIsNotAllowedWithoutTouchingIt() throws IOException {
        try (LocalSite site = new LocalSite((path, out) -> html(out, "secret"))) {
            for (String host : List.of("both.test", "internal.test", "empty.test", "unknown.test")) {
                assertThatThrownBy(() -> fetcher().fetch(site.url(host, "/"))).isInstanceOf(IOException.class);
            }
            assertThat(site.requests).isEmpty();
        }
    }

    @Test
    void connectsToTheAddressItCheckedWithoutASecondResolution() throws IOException {
        try (LocalSite site = new LocalSite((path, out) -> html(out, "checked"))) {
            assertThat(fetcher().fetch(site.url("rebinding.test", "/")).html()).isEqualTo("checked");
            assertThat(resolved).containsExactly("rebinding.test");
        }
    }

    @Test
    void refusesEveryDisguiseOfALocalAddress() throws IOException {
        var strict =
                new PageFetcher(new PublicTargets(), InetAddress::getAllByName, DEFAULT_TLS, OVERALL, OVERALL, LIMIT);
        for (String url : List.of(
                "http://127.0.0.1/",
                "http://localhost/",
                "https://LOCALHOST/",
                "http://[::1]/",
                "http://[::]/",
                "http://[::ffff:127.0.0.1]/",
                "http://[::ffff:7f00:1]/",
                "http://[fe80::1%25en0]/",
                "http://[fd00::1]/",
                "http://0.0.0.0/",
                "http://2130706433/",
                "http://017700000001/",
                "http://0x7f000001/",
                "http://0x7f.0.0.1/",
                "http://127.1/",
                "http://010.0.0.1/",
                "http://169.254.169.254/latest/meta-data",
                "http://10.0.0.1/",
                "http://%31%32%37.0.0.1/",
                "http://127.0.0.1:80@example.org/",
                "http://example.org@127.0.0.1/",
                "http://alex@example.org/",
                "http://example.org:8080/",
                "https://example.org:80/",
                "http://example.org:22/",
                "file:///etc/passwd",
                "gopher://example.org/",
                "//example.org/",
                "example.org",
                "http:example.org",
                "http:///r",
                "http://exa mple.org/",
                "http://example.org\r\nX: 1/")) {
            assertThatThrownBy(() -> strict.fetch(url)).as(url).isInstanceOf(IOException.class);
        }
    }

    @Test
    void refusesOtherAnswersThanAnHtmlPage() throws IOException {
        for (String head : List.of(
                "HTTP/1.1 404 Not Found\nContent-Type: text/html",
                "HTTP/1.1 500 Oops\nContent-Type: text/html",
                "HTTP/1.1 200 OK",
                "HTTP/1.1 200 OK\nContent-Type: application/json",
                "HTTP/1.1 200 OK\nContent-Type: text/plain",
                HTML + "\nContent-Encoding: br",
                HTML + "\nTransfer-Encoding: deflate",
                HTML + "\nContent-Length: -1",
                HTML + "\nContent-Length: many",
                HTML + "\nContent-Length: 50",
                HTML + "\nbroken header",
                "ICY 200 OK")) {
            refused((path, out) -> send(out, head, ascii("short")));
        }
        refused((path, out) -> {});
    }

    @Test
    void refusesABodyThatIsTooLargeHoweverItIsSent() throws IOException {
        byte[] large = new byte[LIMIT + 1];
        refused((path, out) -> send(out, HTML + "\nContent-Length: " + large.length, large));
        refused((path, out) -> send(out, HTML, large));
        refused((path, out) -> send(out, HTML + "\nContent-Encoding: gzip", gzip(new byte[5_000_000])));
        refused((path, out) -> send(out, HTML + "\nTransfer-Encoding: chunked", ascii("7fffffff\r\n")));
        refused((path, out) -> send(out, HTML + "\nTransfer-Encoding: chunked", ascii("zz\r\n")));
        refused((path, out) -> send(out, HTML + "\nTransfer-Encoding: chunked", ascii("5\r\nab")));
        refused((path, out) -> {
            send(out, HTML + "\nTransfer-Encoding: chunked", new byte[0]);
            for (int index = 0; index < LIMIT; index++) {
                out.write(ascii("2\r\nab\r\n"));
            }
        });
        refused((path, out) -> send(out, HTML + "\nX: " + "a".repeat(40_000), new byte[0]));
    }

    @Test
    void acceptsABodyOfExactlyTheLimit() throws IOException {
        try (LocalSite site = new LocalSite((path, out) -> send(out, HTML, new byte[LIMIT]))) {
            assertThat(fetched(site)).hasSize(LIMIT);
        }
    }

    @Test
    void givesUpAfterTheOverallTimeHoweverSlowTheSiteIs() throws IOException {
        for (LocalSite.Answer answer : List.<LocalSite.Answer>of(
                (path, out) -> TimeUnit.SECONDS.sleep(20),
                (path, out) -> trickle(out, "HTTP/1.1 200 OK\r\n"),
                (path, out) -> {
                    send(out, HTML, new byte[0]);
                    trickle(out, "");
                })) {
            long before = System.nanoTime();
            refused(answer);
            assertThat(Duration.ofNanos(System.nanoTime() - before)).isLessThan(Duration.ofSeconds(5));
        }
    }

    private static void trickle(OutputStream out, String first) throws IOException, InterruptedException {
        out.write(ascii(first));
        for (int index = 0; index < 100; index++) {
            out.write('a');
            out.flush();
            TimeUnit.MILLISECONDS.sleep(200);
        }
    }

    @Test
    void givesUpWhenTheNameDoesNotResolveInTime() {
        var slow = new PageFetcher(
                LOOPBACK_ONLY,
                host -> {
                    try {
                        TimeUnit.SECONDS.sleep(20);
                    } catch (InterruptedException stopped) {
                        Thread.currentThread().interrupt();
                    }
                    throw new UnknownHostException(host);
                },
                DEFAULT_TLS,
                OVERALL,
                Duration.ofMillis(300),
                LIMIT);

        assertThatThrownBy(() -> slow.fetch("http://recipes.test/")).isInstanceOf(IOException.class);
    }

    @Test
    void verifiesTheCertificateAgainstTheNameOfTheAddress(@TempDir Path folder) throws Exception {
        KeyStore keys = certificateFor("recipes.test", folder);
        KeyManagerFactory own = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        own.init(keys, "changeit".toCharArray());
        SSLContext server = SSLContext.getInstance("TLS");
        server.init(own.getKeyManagers(), null, null);
        TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(keys);
        SSLContext client = SSLContext.getInstance("TLS");
        client.init(null, trust.getTrustManagers(), null);
        try (LocalSite site = new LocalSite(server, (path, out) -> html(out, "secured"))) {
            var trusting = fetcher(client.getSocketFactory());

            assertThat(trusting.fetch("https://recipes.test:" + site.port() + "/")
                            .html())
                    .isEqualTo("secured");
            assertThatThrownBy(() -> trusting.fetch("https://other.test:" + site.port() + "/"))
                    .isInstanceOf(IOException.class);
            assertThatThrownBy(() -> trusting.fetch("https://127.0.0.1:" + site.port() + "/"))
                    .isInstanceOf(IOException.class);
            assertThatThrownBy(() -> fetcher().fetch("https://recipes.test:" + site.port() + "/"))
                    .isInstanceOf(IOException.class);
        }
    }

    private static KeyStore certificateFor(String host, Path folder)
            throws IOException, InterruptedException, GeneralSecurityException {
        Path file = folder.resolve("site.p12");
        Process keytool = new ProcessBuilder(
                        Path.of(System.getProperty("java.home"), "bin", "keytool")
                                .toString(),
                        "-genkeypair",
                        "-alias",
                        "site",
                        "-keyalg",
                        "EC",
                        "-dname",
                        "CN=" + host,
                        "-ext",
                        "SAN=dns:" + host,
                        "-validity",
                        "1",
                        "-storetype",
                        "PKCS12",
                        "-storepass",
                        "changeit",
                        "-keystore",
                        file.toString())
                .redirectErrorStream(true)
                .start();
        assertThat(keytool.waitFor()).isZero();
        KeyStore keys = KeyStore.getInstance("PKCS12");
        try (InputStream in = new FileInputStream(file.toFile())) {
            keys.load(in, "changeit".toCharArray());
        }
        return keys;
    }

    @Test
    void encodesTheSpacesAndBarsOfALinkAsABrowserDoes() throws IOException {
        try (LocalSite site = new LocalSite((path, out) -> {
            if (path.startsWith("/a%20b")) {
                LocalSite.send(out, "HTTP/1.1 302 Found\nLocation: /c d|e", new byte[0]);
            } else {
                html(out, path);
            }
        })) {
            assertThat(fetcher().fetch(site.url("recipes.test", "/a b?q=x|y")).html())
                    .isEqualTo("/c%20d%7Ce");
            assertThat(site.requests.getFirst()).startsWith("GET /a%20b?q=x%7Cy HTTP/1.1");
        }
    }

    @Test
    void goesThroughNoProxy() throws IOException {
        ProxySelector usual = ProxySelector.getDefault();
        ProxySelector.setDefault(new ProxySelector() {
            @Override
            public List<Proxy> select(URI uri) {
                return List.of(new Proxy(Proxy.Type.SOCKS, new InetSocketAddress("127.0.0.1", 1)));
            }

            @Override
            public void connectFailed(URI uri, SocketAddress address, IOException failure) {}
        });
        try (LocalSite site = new LocalSite((path, out) -> html(out, "direct"))) {
            assertThat(fetched(site)).isEqualTo("direct");
        } finally {
            ProxySelector.setDefault(usual);
        }
    }
}
