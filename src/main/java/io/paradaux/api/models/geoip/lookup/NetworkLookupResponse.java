package io.paradaux.api.models.geoip.lookup;

import java.util.List;

/**
 * Result of looking up a CIDR range: every city and ASN block overlapping it,
 * ordered by network. {@code truncated} is true when either list hit the limit
 * and more blocks exist; query a smaller range to see them.
 */
public record NetworkLookupResponse(
        String network,
        IpScope scope,
        List<CityBlockInfo> cityBlocks,
        List<AsnInfo> asnBlocks,
        boolean truncated,
        String attribution) {
}
