package io.paradaux.api.models.geoip.lookup;

/** The autonomous system announcing a network block. */
public record AsnInfo(String network, Integer number, String organization) {
}
