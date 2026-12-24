package io.paradaux.api.utils;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.net.InetAddress;

import static org.assertj.core.api.Assertions.assertThat;

class IPUtilsTest {

    @ParameterizedTest
    @CsvSource({
            "8.8.8.8, 8.8.8.8",
            "2001:0DB8:0000:0000:0000:0000:0000:0001, 2001:db8::1",
            "::, ::",
            "::1, ::1",
            "1::, 1::",
            // a single zero group is not shortened
            "2001:db8:0:1:1:1:1:1, 2001:db8:0:1:1:1:1:1",
            // the longest run wins; the first on a tie
            "2001:0:0:1:0:0:0:1, 2001:0:0:1::1",
            "2001:db8:0:0:1:0:0:1, 2001:db8::1:0:0:1",
            "fe80:0:0:0:0:0:0:0, fe80::",
            "::ffff:1.2.3.4, 1.2.3.4",
    })
    void formatsAddressesCanonically(String input, String expected) {
        assertThat(IPUtils.format(IPUtils.parse(input).orElseThrow())).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "185.199.109.77, 24, 185.199.109.0",
            "185.199.109.77, 25, 185.199.109.0",
            "185.199.109.200, 25, 185.199.109.128",
            "185.199.109.77, 32, 185.199.109.77",
            "185.199.109.77, 0, 0.0.0.0",
            "2a00:1450:4fff:ffff::1, 36, 2a00:1450:4000::",
            "2a00:1450::1, 128, 2a00:1450::1",
    })
    void clearsHostBits(String address, int prefixLength, String expected) {
        InetAddress network = IPUtils.networkOf(IPUtils.parse(address).orElseThrow(), prefixLength).orElseThrow();

        assertThat(IPUtils.format(network)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"8.8.8.8, 33", "8.8.8.8, -1", "2a00::1, 129"})
    void rejectsPrefixLengthsOutsideTheAddressFamily(String address, int prefixLength) {
        assertThat(IPUtils.networkOf(IPUtils.parse(address).orElseThrow(), prefixLength)).isEmpty();
    }
}
