package dev.elianhidalgo.portfolio.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ClientAddressTests {

    @Test
    void ipv6AddressesInTheSame64ShareAKey() {
        String first = ClientAddress.keyFor("2001:db8:1:2:aaaa::1");
        assertThat(first).isEqualTo(ClientAddress.keyFor("2001:db8:1:2:bbbb::9")).endsWith("/64");
    }

    @Test
    void differentIpv6PrefixesGetDifferentKeys() {
        assertThat(ClientAddress.keyFor("2001:db8:1:2::1")).isNotEqualTo(ClientAddress.keyFor("2001:db8:1:3::1"));
    }

    @Test
    void ipv4MappedIpv6CountsAsIpv4() {
        assertThat(ClientAddress.keyFor("::ffff:203.0.113.7")).isEqualTo("203.0.113.7");
    }

    @Test
    void ipv4IsUnchanged() {
        assertThat(ClientAddress.keyFor("203.0.113.7")).isEqualTo("203.0.113.7");
    }

    @Test
    void nonLiteralValuesAreKeptRawWithoutLookup() {
        assertThat(ClientAddress.keyFor("example.com")).isEqualTo("example.com");
        assertThat(ClientAddress.keyFor("not an ip")).isEqualTo("not an ip");
    }
}
