package io.paradaux.api.controllers;

import io.paradaux.api.jobs.MaxMindSyncJob;
import io.paradaux.api.models.annotations.ProtectedRoute;
import io.paradaux.api.services.GeoIPInformationService;
import io.paradaux.api.utils.IPUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/geoip")
@RequiredArgsConstructor
public class GeoIPController {

    private final GeoIPInformationService geoIPInformationService;
    private final MaxMindSyncJob maxMindSyncJob;

    @GetMapping("/lookup/{ipAddress}")
    public Map<String, Object> lookup(@PathVariable String ipAddress) {
        String ip = IPUtils.normalizeIp(ipAddress)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a valid IPv4 or IPv6 address"));
        return geoIPInformationService.lookupIP(ip);
    }

    @PostMapping("/sync")
    @ProtectedRoute
    public ResponseEntity<String> syncGeoIPData() {
        maxMindSyncJob.runSync();
        return ResponseEntity.accepted().body("MaxMind sync started");
    }
}
