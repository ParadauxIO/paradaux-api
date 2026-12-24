package io.paradaux.api.models.geoip.lookup;

/**
 * Result of looking up a single address. {@code network}, {@code location} and
 * {@code asn} are null when nothing is known, which is always the case for
 * addresses whose {@code scope} is not PUBLIC.
 */
public record IpLookupResponse(
        String ip,
        IpScope scope,
        String network,
        GeoLocation location,
        AsnInfo asn,
        String attribution) {
}
