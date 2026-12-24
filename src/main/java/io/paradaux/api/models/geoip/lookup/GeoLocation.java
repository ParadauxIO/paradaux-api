package io.paradaux.api.models.geoip.lookup;

import java.util.List;

/**
 * Where a network block is located. Any field can be null when MaxMind has no
 * data for it; {@code subdivisions} is ordered from largest to smallest and may
 * be empty.
 */
public record GeoLocation(
        Named continent,
        Named country,
        Boolean inEuropeanUnion,
        List<Named> subdivisions,
        String city,
        String postalCode,
        String timeZone,
        Double latitude,
        Double longitude,
        Integer accuracyRadiusKm) {
}
