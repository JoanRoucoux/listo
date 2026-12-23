package com.roucoux.listo.adapter.client.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import org.junit.jupiter.api.Test;

class PublicTargetsTest {

    private final PublicTargets targets = new PublicTargets();

    @Test
    void refusesEveryAddressThatIsNotPublic() throws UnknownHostException {
        for (String address : List.of(
                "0.0.0.0",
                "0.1.2.3",
                "10.0.0.1",
                "100.64.0.1",
                "100.127.255.254",
                "127.0.0.1",
                "127.255.255.254",
                "169.254.169.254",
                "172.16.0.1",
                "172.31.255.254",
                "192.0.0.1",
                "192.0.2.1",
                "192.88.99.1",
                "192.168.1.1",
                "198.18.0.1",
                "198.19.255.254",
                "198.51.100.1",
                "203.0.113.1",
                "224.0.0.1",
                "239.255.255.250",
                "240.0.0.1",
                "255.255.255.255",
                "::",
                "::1",
                "::ffff:127.0.0.1",
                "::ffff:10.0.0.1",
                "::ffff:169.254.169.254",
                "::127.0.0.1",
                "::ffff:0:7f00:1",
                "64:ff9b::7f00:1",
                "64:ff9b:1::1",
                "100::1",
                "2001::1",
                "2001:db8::1",
                "2002:7f00:1::1",
                "3fff::1",
                "5f00::1",
                "fc00::1",
                "fd12:3456:789a::1",
                "fe80::1",
                "fec0::1",
                "ff02::1")) {
            assertThat(targets.allows(InetAddress.getByName(address)))
                    .as(address)
                    .isFalse();
        }
    }

    @Test
    void allowsPublicAddresses() throws UnknownHostException {
        for (String address : List.of(
                "1.1.1.1",
                "8.8.8.8",
                "93.184.216.34",
                "100.63.255.255",
                "100.128.0.1",
                "172.15.255.255",
                "172.32.0.1",
                "192.0.1.1",
                "198.20.0.1",
                "223.255.255.254",
                "::ffff:8.8.8.8",
                "2001:4860:4860::8888",
                "2606:4700:4700::1111",
                "2a01:e0a::1")) {
            assertThat(targets.allows(InetAddress.getByName(address)))
                    .as(address)
                    .isTrue();
        }
    }

    @Test
    void allowsTheDefaultPortOfEachSchemeOnly() {
        assertThat(targets.allowsPort("http", 80)).isTrue();
        assertThat(targets.allowsPort("https", 443)).isTrue();
        assertThat(targets.allowsPort("http", 443)).isFalse();
        assertThat(targets.allowsPort("https", 80)).isFalse();
        assertThat(targets.allowsPort("http", 8080)).isFalse();
        assertThat(targets.allowsPort("https", 8443)).isFalse();
        assertThat(targets.allowsPort("http", 22)).isFalse();
        assertThat(targets.allowsPort("ftp", 21)).isFalse();
    }
}
