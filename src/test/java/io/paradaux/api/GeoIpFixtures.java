package io.paradaux.api;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Writes a miniature MaxMind GeoLite2 CSV export in the layout the importer expects. */
final class GeoIpFixtures {

    static final String LOCATIONS_HEADER = "geoname_id,locale_code,continent_code,continent_name,country_iso_code,country_name,"
            + "subdivision_1_iso_code,subdivision_1_name,subdivision_2_iso_code,subdivision_2_name,city_name,metro_code,"
            + "time_zone,is_in_european_union";
    static final String CITY_BLOCKS_HEADER = "network,geoname_id,registered_country_geoname_id,represented_country_geoname_id,"
            + "is_anonymous_proxy,is_satellite_provider,postal_code,latitude,longitude,accuracy_radius,is_anycast";
    static final String ASN_BLOCKS_HEADER = "network,autonomous_system_number,autonomous_system_organization";

    private GeoIpFixtures() {
    }

    static final String DUBLIN = "2964574,en,EU,Europe,IE,Ireland,L,Leinster,,,Dublin,,Europe/Dublin,1";
    static final String LONDON = "2643743,en,EU,Europe,GB,United Kingdom,ENG,England,GLA,Greater London,London,,Europe/London,0";

    /**
     * Dublin on 185.199.108.0/24 and 2a00:1450::/32, London on 185.199.109.0/24, all
     * announced by AS64500 "Example Net" (185.199.108.0/22 and 2a00:1450::/32). Also a
     * block covering 10.0.0.0/8, which must never be served: private space is answered
     * without consulting the data.
     */
    static Path standard(Path dir) throws IOException {
        return write(dir,
                List.of(DUBLIN, LONDON),
                List.of("185.199.108.0/24,2964574,2963597,,0,0,D02,53.3331,-6.2489,20,0",
                        "185.199.109.0/24,2643743,2635167,,0,0,EC1,51.5074,-0.1278,10,0",
                        "10.0.0.0/8,2643743,2635167,,0,0,EC1,51.5074,-0.1278,10,0"),
                List.of("2a00:1450::/32,2964574,2963597,,0,0,,53.3331,-6.2489,100,0"),
                List.of("185.199.108.0/22,64500,Example Net"),
                List.of("2a00:1450::/32,64500,Example Net"));
    }

    static Path write(Path dir, List<String> locations, List<String> cityV4, List<String> cityV6,
                      List<String> asnV4, List<String> asnV6) throws IOException {
        csv(dir.resolve("city/GeoLite2-City-Locations-en.csv"), LOCATIONS_HEADER, locations);
        csv(dir.resolve("city/GeoLite2-City-Blocks-IPv4.csv"), CITY_BLOCKS_HEADER, cityV4);
        csv(dir.resolve("city/GeoLite2-City-Blocks-IPv6.csv"), CITY_BLOCKS_HEADER, cityV6);
        csv(dir.resolve("asn/GeoLite2-ASN-Blocks-IPv4.csv"), ASN_BLOCKS_HEADER, asnV4);
        csv(dir.resolve("asn/GeoLite2-ASN-Blocks-IPv6.csv"), ASN_BLOCKS_HEADER, asnV6);
        return dir;
    }

    private static void csv(Path file, String header, List<String> rows) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, header + "\n" + String.join("\n", rows) + "\n");
    }
}
