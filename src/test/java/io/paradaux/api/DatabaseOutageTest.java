package io.paradaux.api;

import io.paradaux.api.services.CloudflareTurnstileService;
import io.paradaux.api.services.DiscordService;
import io.paradaux.api.services.RateLimitingService;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.File;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Takes PostgreSQL away from a running application and brings it back, over real
 * HTTP with the production port layout. What Kubernetes and callers must see:
 * readiness fails, liveness does not, requests fail in bounded time, and service
 * resumes without restarting the application.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
@ActiveProfiles("test")
@DirtiesContext
class DatabaseOutageTest {

    // Own server (not the one shared by the other tests) on a fixed port and data
    // directory, so it can be stopped and started again as "the same" database.
    private static final int PORT = freePort();
    private static final File DATA_DIR = tempDir();
    private static EmbeddedPostgres postgres = startPostgres();

    @Value("${local.server.port}")
    int appPort;

    @Value("${local.management.port}")
    int managementPort;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoBean
    RateLimitingService rateLimitingService;

    @MockitoBean
    CloudflareTurnstileService turnstileService;

    @MockitoBean
    DiscordService discordService;

    private final HttpClient http = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:postgresql://localhost:" + PORT + "/postgres");
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "");
    }

    @BeforeEach
    void allowRequests() {
        when(rateLimitingService.isAllowed(anyString())).thenReturn(true);
    }

    @AfterAll
    static void stopPostgres() throws IOException {
        postgres.close();
    }

    @Test
    void outageFailsReadinessOnlyAndServiceRecoversWithoutRestart() throws Exception {
        assertThat(status(managementPort, "/actuator/health/readiness")).isEqualTo(200);
        assertThat(status(appPort, "/api/geoip/lookup/8.8.8.8")).isEqualTo(200);

        postgres.close();

        long started = System.nanoTime();
        assertThat(status(appPort, "/api/geoip/lookup/8.8.8.8")).isEqualTo(500);
        assertThat(Duration.ofNanos(System.nanoTime() - started))
                .as("a request during the outage fails fast instead of hanging")
                .isLessThan(Duration.ofSeconds(10));
        assertThat(status(managementPort, "/actuator/health/readiness")).isEqualTo(503);
        assertThat(status(managementPort, "/actuator/health/liveness"))
                .as("restarting the pod would not fix the database").isEqualTo(200);
        // requests that need no database still work
        assertThat(status(appPort, "/api/geoip/lookup/10.0.0.1")).isEqualTo(200);

        postgres = startPostgres();

        awaitStatus(managementPort, "/actuator/health/readiness", 200, Duration.ofSeconds(30));
        assertThat(status(appPort, "/api/geoip/lookup/8.8.8.8")).isEqualTo(200);
        // and the write path
        HttpResponse<String> visit = http.send(HttpRequest.newBuilder(uri(appPort, "/api/analytics/visits/visit"))
                .header("X-SECRET", "test-secret").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"ipAddress\":\"192.0.2.1\",\"userAgent\":\"Mozilla/5.0 Firefox/140.0\",\"project\":\"outage.example\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertThat(visit.statusCode()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM analytics.visits WHERE project = 'outage.example'",
                Integer.class)).isEqualTo(1);
    }

    private void awaitStatus(int port, String path, int expected, Duration timeout) throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();
        int last;
        while ((last = status(port, path)) != expected) {
            assertThat(System.nanoTime()).as("%s still answered %d after %s", path, last, timeout).isLessThan(deadline);
            Thread.sleep(500);
        }
    }

    private int status(int port, String path) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(port, path)).build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private static URI uri(int port, String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static EmbeddedPostgres startPostgres() {
        try {
            return EmbeddedPostgres.builder()
                    .setPort(PORT)
                    .setDataDirectory(DATA_DIR)
                    .setCleanDataDirectory(false)
                    .start();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static File tempDir() {
        try {
            File dir = Files.createTempDirectory("outage-pg-").toFile();
            dir.deleteOnExit();
            return dir;
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
