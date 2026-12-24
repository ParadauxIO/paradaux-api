package io.paradaux.api;

import io.paradaux.api.services.GeoIPInformationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GeoIpTest extends IntegrationTest {

    @Autowired
    GeoIPInformationService geoIp;

    @TempDir
    Path tempDir;

    @BeforeEach
    void importStandardData() throws IOException {
        geoIp.importAllData(GeoIpFixtures.standard(tempDir.resolve("standard")));
    }

    // ── Single address ──────────────────────────────────────────────────────────

    @Test
    void lookupReturnsLocationAndAsn() throws Exception {
        mvc.perform(get("/api/geoip/lookup/185.199.108.7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ip").value("185.199.108.7"))
                .andExpect(jsonPath("$.scope").value("PUBLIC"))
                .andExpect(jsonPath("$.network").value("185.199.108.0/24"))
                .andExpect(jsonPath("$.location.continent.code").value("EU"))
                .andExpect(jsonPath("$.location.continent.name").value("Europe"))
                .andExpect(jsonPath("$.location.country.code").value("IE"))
                .andExpect(jsonPath("$.location.country.name").value("Ireland"))
                .andExpect(jsonPath("$.location.inEuropeanUnion").value(true))
                .andExpect(jsonPath("$.location.subdivisions", hasSize(1)))
                .andExpect(jsonPath("$.location.subdivisions[0].code").value("L"))
                .andExpect(jsonPath("$.location.subdivisions[0].name").value("Leinster"))
                .andExpect(jsonPath("$.location.city").value("Dublin"))
                .andExpect(jsonPath("$.location.postalCode").value("D02"))
                .andExpect(jsonPath("$.location.timeZone").value("Europe/Dublin"))
                .andExpect(jsonPath("$.location.latitude").value(53.3331))
                .andExpect(jsonPath("$.location.longitude").value(-6.2489))
                .andExpect(jsonPath("$.location.accuracyRadiusKm").value(20))
                .andExpect(jsonPath("$.asn.network").value("185.199.108.0/22"))
                .andExpect(jsonPath("$.asn.number").value(64500))
                .andExpect(jsonPath("$.asn.organization").value("Example Net"))
                .andExpect(jsonPath("$.attribution").isNotEmpty())
                // the provisional fields of the old response are gone
                .andExpect(jsonPath("$.details").doesNotExist())
                .andExpect(jsonPath("$.city").doesNotExist());
    }

    @Test
    void subdivisionsAreListedLargestFirst() throws Exception {
        mvc.perform(get("/api/geoip/lookup/185.199.109.1"))
                .andExpect(jsonPath("$.location.subdivisions[*].code", contains("ENG", "GLA")))
                .andExpect(jsonPath("$.location.subdivisions[*].name", contains("England", "Greater London")))
                .andExpect(jsonPath("$.location.inEuropeanUnion").value(false));
    }

    @Test
    void ipv6IsLookedUpAndEchoedInCanonicalForm() throws Exception {
        mvc.perform(get("/api/geoip/lookup/2A00:1450:0:0:0:0:0:1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ip").value("2a00:1450::1"))
                .andExpect(jsonPath("$.network").value("2a00:1450::/32"))
                .andExpect(jsonPath("$.location.city").value("Dublin"))
                .andExpect(jsonPath("$.asn.number").value(64500));
    }

    @Test
    void publicAddressWithoutDataIsOkWithNulls() throws Exception {
        mvc.perform(get("/api/geoip/lookup/1.1.1.1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("PUBLIC"))
                .andExpect(jsonPath("$.network").value((Object) null))
                .andExpect(jsonPath("$.location").value((Object) null))
                .andExpect(jsonPath("$.asn").value((Object) null));
    }

    @ParameterizedTest
    @CsvSource({
            "10.1.2.3, PRIVATE", "172.16.0.1, PRIVATE", "172.31.255.255, PRIVATE", "192.168.1.1, PRIVATE",
            "fd12:3456::1, PRIVATE", "::ffff:10.0.0.1, PRIVATE",
            "100.64.0.1, CARRIER_NAT", "100.127.255.255, CARRIER_NAT",
            "127.0.0.1, LOOPBACK", "::1, LOOPBACK",
            "169.254.10.10, LINK_LOCAL", "fe80::1, LINK_LOCAL",
            "224.0.0.251, MULTICAST", "ff02::1, MULTICAST",
            "0.0.0.0, RESERVED", "203.0.113.7, RESERVED", "255.255.255.255, RESERVED", "2001:db8::1, RESERVED",
    })
    void specialPurposeAddressesReportTheirScopeAndNoGeoData(String ip, String scope) throws Exception {
        mvc.perform(get("/api/geoip/lookup/" + ip))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value(scope))
                // 10.0.0.0/8 has a (bogus) block in the data: it must not leak out
                .andExpect(jsonPath("$.network").value((Object) null))
                .andExpect(jsonPath("$.location").value((Object) null))
                .andExpect(jsonPath("$.asn").value((Object) null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"172.32.0.1", "100.128.0.1", "11.0.0.1", "192.169.0.1", "fec0::1", "2001:db9::1"})
    void addressesJustOutsideSpecialRangesArePublic(String ip) throws Exception {
        mvc.perform(get("/api/geoip/lookup/" + ip)).andExpect(jsonPath("$.scope").value("PUBLIC"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"notanip", "999.1.1.1", "185.199.108.0%2F24", "example.com", "fe80::1%25eth0", "1.1.1.1'--"})
    void lookupRejectsAnythingThatIsNotAnIpAddress(String input) throws Exception {
        mvc.perform(get("/api/geoip/lookup/" + input)).andExpect(status().isBadRequest());
    }

    // ── CIDR range ──────────────────────────────────────────────────────────────

    @Test
    void rangeLookupListsEveryOverlappingBlockInNetworkOrder() throws Exception {
        mvc.perform(get("/api/geoip/lookup/185.199.108.0/22"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.network").value("185.199.108.0/22"))
                .andExpect(jsonPath("$.scope").value("PUBLIC"))
                .andExpect(jsonPath("$.cityBlocks[*].network", contains("185.199.108.0/24", "185.199.109.0/24")))
                .andExpect(jsonPath("$.cityBlocks[*].location.city", contains("Dublin", "London")))
                .andExpect(jsonPath("$.cityBlocks[0].location.country.code").value("IE"))
                .andExpect(jsonPath("$.asnBlocks", hasSize(1)))
                .andExpect(jsonPath("$.asnBlocks[0].network").value("185.199.108.0/22"))
                .andExpect(jsonPath("$.asnBlocks[0].number").value(64500))
                .andExpect(jsonPath("$.asnBlocks[0].organization").value("Example Net"))
                .andExpect(jsonPath("$.truncated").value(false))
                .andExpect(jsonPath("$.attribution").isNotEmpty());
    }

    @Test
    void rangeLookupIgnoresHostBitsAndFindsBlocksLargerThanTheRange() throws Exception {
        mvc.perform(get("/api/geoip/lookup/185.199.109.77/25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.network").value("185.199.109.0/25"))
                // only the block containing the range, not its neighbour
                .andExpect(jsonPath("$.cityBlocks[*].network", contains("185.199.109.0/24")))
                .andExpect(jsonPath("$.asnBlocks[*].network", contains("185.199.108.0/22")));
    }

    @Test
    void rangeLookupSupportsIpv6() throws Exception {
        mvc.perform(get("/api/geoip/lookup/2a00:1450:4000::/36"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.network").value("2a00:1450:4000::/36"))
                .andExpect(jsonPath("$.cityBlocks[*].network", contains("2a00:1450::/32")))
                .andExpect(jsonPath("$.asnBlocks[*].number", contains(64500)));
    }

    @Test
    void rangeWithoutDataReturnsEmptyLists() throws Exception {
        mvc.perform(get("/api/geoip/lookup/1.1.1.0/24"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cityBlocks", hasSize(0)))
                .andExpect(jsonPath("$.asnBlocks", hasSize(0)))
                .andExpect(jsonPath("$.truncated").value(false));
    }

    @Test
    void privateRangeReportsItsScopeAndNoBlocks() throws Exception {
        mvc.perform(get("/api/geoip/lookup/10.20.0.0/16"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("PRIVATE"))
                .andExpect(jsonPath("$.cityBlocks", hasSize(0)))
                .andExpect(jsonPath("$.asnBlocks", hasSize(0)));
    }

    @Test
    void rangeLookupIsCappedAndSaysSo() throws Exception {
        List<String> hosts = IntStream.range(0, 130)
                .mapToObj(i -> "185.199.110.%d/32,2964574,2963597,,0,0,D02,53.3331,-6.2489,20,0".formatted(i))
                .toList();
        geoIp.importAllData(GeoIpFixtures.write(tempDir.resolve("many"),
                List.of(GeoIpFixtures.DUBLIN), hosts, List.of(), List.of("185.199.108.0/22,64500,Example Net"), List.of()));

        mvc.perform(get("/api/geoip/lookup/185.199.110.0/24"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cityBlocks", hasSize(100)))
                .andExpect(jsonPath("$.cityBlocks[0].network").value("185.199.110.0/32"))
                .andExpect(jsonPath("$.cityBlocks[99].network").value("185.199.110.99/32"))
                .andExpect(jsonPath("$.truncated").value(true));
        // a range that fits is complete
        mvc.perform(get("/api/geoip/lookup/185.199.110.0/26"))
                .andExpect(jsonPath("$.cityBlocks", hasSize(64)))
                .andExpect(jsonPath("$.truncated").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"185.199.0.0/15", "0.0.0.0/0", "2a00::/31", "185.199.108.0/33", "2a00:1450::/129",
            "185.199.108.0/-1", "185.199.108.0/abc", "notanip/24"})
    void rangeLookupRejectsOversizedOrMalformedRanges(String range) throws Exception {
        mvc.perform(get("/api/geoip/lookup/" + range)).andExpect(status().isBadRequest());
    }

    // ── Import ──────────────────────────────────────────────────────────────────

    @Test
    void importReplacesBlocksFromThePreviousDataSet() throws Exception {
        geoIp.importAllData(GeoIpFixtures.write(tempDir.resolve("second"),
                List.of("2964574,en,EU,Europe,IE,Ireland,L,Leinster,,,Baile Átha Cliath,,Europe/Dublin,1"),
                List.of("185.199.111.0/24,2964574,2963597,,0,0,D08,53.34,-6.27,5,0"),
                List.of(),
                List.of("185.199.111.0/24,64501,Renamed Net"),
                List.of()));

        // the block that is no longer published is gone
        mvc.perform(get("/api/geoip/lookup/185.199.108.7"))
                .andExpect(jsonPath("$.location").value((Object) null))
                .andExpect(jsonPath("$.asn").value((Object) null));
        // the new block is served, with the refreshed location row
        mvc.perform(get("/api/geoip/lookup/185.199.111.9"))
                .andExpect(jsonPath("$.location.postalCode").value("D08"))
                .andExpect(jsonPath("$.location.city").value("Baile Átha Cliath"))
                .andExpect(jsonPath("$.asn.organization").value("Renamed Net"));
    }

    @Test
    void failedImportLeavesThePreviousDataInPlace() throws Exception {
        Path broken = GeoIpFixtures.write(tempDir.resolve("broken"),
                List.of("2964574,en,EU,Europe,IE,Ireland,L,Leinster,,,Overwritten,,Europe/Dublin,1"),
                List.of("185.199.111.0/24,2964574,2963597,,0,0,D08,53.34,-6.27,5,0"),
                List.of(),
                List.of("185.199.111.0/24,64501,Other Net"),
                List.of());
        // fails late: after the old blocks were deleted and new rows were inserted
        Files.delete(broken.resolve("city/GeoLite2-City-Blocks-IPv6.csv"));

        assertThatThrownBy(() -> geoIp.importAllData(broken)).isInstanceOf(IOException.class);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM geoip.city_block", Integer.class)).isEqualTo(4);
        mvc.perform(get("/api/geoip/lookup/185.199.108.7"))
                .andExpect(jsonPath("$.location.postalCode").value("D02"))
                .andExpect(jsonPath("$.location.city").value("Dublin"))
                .andExpect(jsonPath("$.asn.organization").value("Example Net"));
        mvc.perform(get("/api/geoip/lookup/185.199.111.9")).andExpect(jsonPath("$.location").value((Object) null));
    }

    @Test
    void manualSyncRequiresTheSecret() throws Exception {
        mvc.perform(post("/api/geoip/sync")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/geoip/sync").header("X-SECRET", "wrong")).andExpect(status().isUnauthorized());
    }
}
