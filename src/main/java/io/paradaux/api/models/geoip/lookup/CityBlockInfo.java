package io.paradaux.api.models.geoip.lookup;

/** One GeoLite2 city block and its location. */
public record CityBlockInfo(String network, GeoLocation location) {
}
