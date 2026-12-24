package io.paradaux.api.models.geoip;

import lombok.Data;

/** A geoip.city_block row joined with its geoip.location, as read by lookups. */
@Data
public class CityBlockRow {
    private String network;
    private String postalCode;
    private Double latitude;
    private Double longitude;
    private Integer accuracyRadius;
    private String continentCode;
    private String continentName;
    private String countryIsoCode;
    private String countryName;
    private String subdivision1IsoCode;
    private String subdivision1Name;
    private String subdivision2IsoCode;
    private String subdivision2Name;
    private String cityName;
    private String timeZone;
    private Boolean isInEuropeanUnion;
}
