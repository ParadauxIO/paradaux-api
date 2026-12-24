package io.paradaux.api.jobs;

import io.paradaux.api.services.DiscordService;
import io.paradaux.api.services.GeoIPInformationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@Slf4j
@RequiredArgsConstructor
public class MaxMindSyncJob {

    private final GeoIPInformationService geoIPInformationService;
    private final DiscordService discordService;

    /** A sync takes minutes; a manual trigger must not overlap the scheduled one. */
    private final AtomicBoolean running = new AtomicBoolean();

    @Scheduled(cron = "0 0 3 * * WED")
    public void refreshMaxMindDbScheduled() {
        runSync();
    }

    @Async
    public void runSync() {
        if (!running.compareAndSet(false, true)) {
            log.warn("MaxMind GeoIP synchronization already in progress; ignoring this trigger.");
            return;
        }
        try {
            log.info("Starting MaxMind GeoIP data synchronization...");
            notifyDiscord("Starting MaxMind GeoIP data synchronization...", "");

            try {
                geoIPInformationService.importAllData();
            } catch (Exception e) {
                // Catch Exception (not just IOException) — mybatis surfaces DB failures as
                // unchecked exceptions, and those must still alert + abort, not be lost.
                log.error("Failed to import MaxMind GeoIP data", e);
                notifyDiscord("MaxMind GeoIP data synchronization failure", String.valueOf(e.getMessage()));
                return;
            }

            notifyDiscord("MaxMind GeoIP data synchronization completed successfully", "");
            log.info("MaxMind GeoIP data synchronization completed successfully.");
        } finally {
            running.set(false);
        }
    }

    /** Notifications are best effort: Discord being down must not stop or fail the sync. */
    private void notifyDiscord(String title, String description) {
        try {
            discordService.sendMessage(title, description, Map.of());
        } catch (RuntimeException e) {
            log.warn("Could not send Discord notification '{}': {}", title, e.toString());
        }
    }
}
