package io.paradaux.api.controllers;

import io.paradaux.api.jobs.MaxMindSyncJob;
import io.paradaux.api.models.annotations.ProtectedRoute;
import io.paradaux.api.models.geoip.lookup.IpLookupResponse;
import io.paradaux.api.models.geoip.lookup.NetworkLookupResponse;
import io.paradaux.api.services.GeoIPInformationService;
import io.paradaux.api.utils.IPUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.net.Inet4Address;
import java.net.InetAddress;

import static io.paradaux.api.services.GeoIPInformationService.MIN_IPV4_PREFIX_LENGTH;
import static io.paradaux.api.services.GeoIPInformationService.MIN_IPV6_PREFIX_LENGTH;

@RestController
@RequestMapping("/api/geoip")
@RequiredArgsConstructor
@Tag(name = "GeoIP", description = "Location and network owner of IP addresses, from MaxMind GeoLite2 data")
public class GeoIPController {

    private final GeoIPInformationService geoIPInformationService;
    private final MaxMindSyncJob maxMindSyncJob;

    @GetMapping("/lookup/{ip}")
    @Operation(summary = "Look up one IP address",
            description = "Returns the most specific city block and ASN block containing the address. "
                    + "Private, loopback and other special-purpose addresses are reported through `scope` "
                    + "with no location or ASN.")
    public IpLookupResponse lookup(
            @Parameter(description = "IPv4 or IPv6 address", example = "8.8.8.8") @PathVariable String ip) {
        return geoIPInformationService.lookupIP(parseAddress(ip));
    }

    @GetMapping("/lookup/{address}/{prefixLength}")
    @Operation(summary = "Look up a CIDR range",
            description = "Returns up to 100 city blocks and 100 ASN blocks overlapping the range, ordered by "
                    + "network; `truncated` tells whether more exist. Host bits in the address are ignored. "
                    + "The range can be at most a /16 for IPv4 or a /32 for IPv6.")
    public NetworkLookupResponse lookupNetwork(
            @Parameter(description = "Any address inside the range", example = "8.8.8.0") @PathVariable String address,
            @Parameter(description = "Prefix length", example = "24") @PathVariable int prefixLength) {
        InetAddress parsed = parseAddress(address);
        int minimum = parsed instanceof Inet4Address ? MIN_IPV4_PREFIX_LENGTH : MIN_IPV6_PREFIX_LENGTH;
        if (prefixLength < minimum) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Range too large: the prefix length must be at least " + minimum);
        }
        InetAddress network = IPUtils.networkOf(parsed, prefixLength)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Prefix length out of range"));
        return geoIPInformationService.lookupNetwork(network, prefixLength);
    }

    @PostMapping("/sync")
    @ProtectedRoute
    @Operation(summary = "Start a MaxMind GeoLite2 import now",
            description = "Runs in the background; a request made while an import is running is ignored.")
    public ResponseEntity<String> syncGeoIPData() {
        maxMindSyncJob.runSync();
        return ResponseEntity.accepted().body("MaxMind sync started");
    }

    private static InetAddress parseAddress(String candidate) {
        return IPUtils.parse(candidate)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a valid IPv4 or IPv6 address"));
    }
}
