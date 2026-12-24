package io.paradaux.api.models.geoip.lookup;

/** A coded place: continent ("EU"), country (ISO 3166-1 "IE") or subdivision (ISO 3166-2 "L"). */
public record Named(String code, String name) {
}
