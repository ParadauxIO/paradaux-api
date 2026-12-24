package io.paradaux.api;

import io.paradaux.api.services.GeoIPInformationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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

    @Test
    void lookupReturnsCityLocationAndAsn() throws Exception {
        mvc.perform(get("/api/geoip/lookup/203.0.113.7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ip").value("203.0.113.7"))
                // snake_case columns must reach the camelCase model, or `location` is never resolved
                .andExpect(jsonPath("$.city.network").value("203.0.113.0/24"))
                .andExpect(jsonPath("$.city.geonameId").value(2964574))
                .andExpect(jsonPath("$.city.registeredCountryGeonameId").value(2963597))
                .andExpect(jsonPath("$.city.postalCode").value("D02"))
                .andExpect(jsonPath("$.city.accuracyRadius").value(20))
                .andExpect(jsonPath("$.city.isAnonymousProxy").value(false))
                .andExpect(jsonPath("$.location.cityName").value("Dublin"))
                .andExpect(jsonPath("$.location.countryIsoCode").value("IE"))
                .andExpect(jsonPath("$.location.subdivision1Name").value("Leinster"))
                .andExpect(jsonPath("$.location.timeZone").value("Europe/Dublin"))
                .andExpect(jsonPath("$.location.isInEuropeanUnion").value(true))
                .andExpect(jsonPath("$.asn.autonomous_system_number").value(64500))
                .andExpect(jsonPath("$.asn.autonomous_system_organization").value("Example Net"))
                .andExpect(jsonPath("$.details.country_name").value("Ireland"));
    }

    @Test
    void lookupSupportsIpv6() throws Exception {
        mvc.perform(get("/api/geoip/lookup/2001:db8::1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city.network").value("2001:db8::/32"))
                .andExpect(jsonPath("$.location.cityName").value("Dublin"));
    }

    @Test
    void lookupOfUnknownAddressIsOkWithEmptyResult() throws Exception {
        mvc.perform(get("/api/geoip/lookup/198.51.100.1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city").doesNotExist())
                .andExpect(jsonPath("$.location").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {"notanip", "999.1.1.1", "203.0.113.0%2F24", "example.com", "fe80::1%25eth0", "1.1.1.1'--"})
    void lookupRejectsAnythingThatIsNotAnIpAddress(String input) throws Exception {
        mvc.perform(get("/api/geoip/lookup/" + input)).andExpect(status().isBadRequest());
    }

    @Test
    void importReplacesBlocksFromThePreviousDataSet() throws Exception {
        geoIp.importAllData(GeoIpFixtures.write(tempDir.resolve("second"),
                List.of("2964574,en,EU,Europe,IE,Ireland,L,Leinster,,,Baile Átha Cliath,,Europe/Dublin,1"),
                List.of("198.51.100.0/24,2964574,2963597,,0,0,D08,53.34,-6.27,5,0"),
                List.of(),
                List.of("198.51.100.0/24,64501,Renamed Net"),
                List.of()));

        // the block that is no longer published is gone
        mvc.perform(get("/api/geoip/lookup/203.0.113.7")).andExpect(jsonPath("$.city").doesNotExist());
        // the new block is served, with the refreshed location row
        mvc.perform(get("/api/geoip/lookup/198.51.100.9"))
                .andExpect(jsonPath("$.city.postalCode").value("D08"))
                .andExpect(jsonPath("$.location.cityName").value("Baile Átha Cliath"))
                .andExpect(jsonPath("$.asn.autonomous_system_organization").value("Renamed Net"));
    }

    @Test
    void failedImportLeavesThePreviousDataInPlace() throws Exception {
        Path broken = GeoIpFixtures.write(tempDir.resolve("broken"),
                List.of("2964574,en,EU,Europe,IE,Ireland,L,Leinster,,,Overwritten,,Europe/Dublin,1"),
                List.of("198.51.100.0/24,2964574,2963597,,0,0,D08,53.34,-6.27,5,0"),
                List.of(),
                List.of("198.51.100.0/24,64501,Other Net"),
                List.of());
        // fails late: after the old blocks were deleted and new rows were inserted
        Files.delete(broken.resolve("city/GeoLite2-City-Blocks-IPv6.csv"));

        assertThatThrownBy(() -> geoIp.importAllData(broken)).isInstanceOf(IOException.class);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM geoip.city_block", Integer.class)).isEqualTo(2);
        mvc.perform(get("/api/geoip/lookup/203.0.113.7"))
                .andExpect(jsonPath("$.city.postalCode").value("D02"))
                .andExpect(jsonPath("$.location.cityName").value("Dublin"))
                .andExpect(jsonPath("$.asn.autonomous_system_organization").value("Example Net"));
        mvc.perform(get("/api/geoip/lookup/198.51.100.9")).andExpect(jsonPath("$.city").doesNotExist());
    }

    @Test
    void manualSyncRequiresTheSecret() throws Exception {
        mvc.perform(post("/api/geoip/sync")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/geoip/sync").header("X-SECRET", "wrong")).andExpect(status().isUnauthorized());
    }
}
