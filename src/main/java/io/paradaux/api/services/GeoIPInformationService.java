package io.paradaux.api.services;

import io.paradaux.api.models.geoip.lookup.IpLookupResponse;
import io.paradaux.api.models.geoip.lookup.NetworkLookupResponse;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Path;

public interface GeoIPInformationService {

    /** Smallest IPv4 prefix length (largest range) a CIDR lookup accepts. */
    int MIN_IPV4_PREFIX_LENGTH = 16;
    /** Smallest IPv6 prefix length (largest range) a CIDR lookup accepts. */
    int MIN_IPV6_PREFIX_LENGTH = 32;
    /** Most city blocks, and most ASN blocks, a CIDR lookup returns. */
    int MAX_BLOCKS = 100;

    void importAllData() throws IOException;

    void importAllData(Path dataDir) throws IOException;

    IpLookupResponse lookupIP(InetAddress address);

    /** @param network a network address, i.e. with the host bits already cleared */
    NetworkLookupResponse lookupNetwork(InetAddress network, int prefixLength);
}
