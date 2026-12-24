package io.paradaux.api.models.geoip.lookup;

/** What kind of address space an IP belongs to. Only PUBLIC addresses have GeoIP data. */
public enum IpScope {
    /** Globally routable. */
    PUBLIC,
    /** RFC 1918 (10/8, 172.16/12, 192.168/16) and IPv6 unique local (fc00::/7). */
    PRIVATE,
    /** RFC 6598 shared address space (100.64/10) used for carrier-grade NAT. */
    CARRIER_NAT,
    LOOPBACK,
    LINK_LOCAL,
    MULTICAST,
    /** Unspecified, documentation, benchmarking and other non-routable special-purpose ranges. */
    RESERVED
}
