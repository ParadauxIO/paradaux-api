package io.paradaux.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the real server the way production does: actuator on its own port, which
 * the public route never fronts. Probes and Prometheus scrape that port.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
class ManagementPortTest extends IntegrationTest {

    @Value("${local.server.port}")
    int appPort;

    @Value("${local.management.port}")
    int managementPort;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void probesAndMetricsAreServedOnTheManagementPort() throws Exception {
        assertThat(managementPort).isNotEqualTo(appPort);

        assertThat(get(managementPort, "/actuator/health/readiness").statusCode()).isEqualTo(200);
        assertThat(get(managementPort, "/actuator/health/liveness").statusCode()).isEqualTo(200);

        HttpResponse<String> metrics = get(managementPort, "/actuator/prometheus");
        assertThat(metrics.statusCode()).isEqualTo(200);
        assertThat(metrics.body()).contains("application=\"paradaux-api\"");
    }

    @Test
    void actuatorIsNotReachableThroughTheApplicationPort() throws Exception {
        assertThat(get(appPort, "/actuator/health").statusCode()).isEqualTo(404);
        assertThat(get(appPort, "/actuator/prometheus").statusCode()).isEqualTo(404);
        // while the API itself is
        assertThat(get(appPort, "/api/analytics/visits/projects").statusCode()).isEqualTo(200);
    }

    private HttpResponse<String> get(int port, String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
