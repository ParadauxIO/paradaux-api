package io.paradaux.api;

import io.paradaux.api.services.VisitsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VisitsTest extends IntegrationTest {

    private static final String BROWSER = "Mozilla/5.0 (X11; Linux x86_64; rv:140.0) Gecko/20100101 Firefox/140.0";

    @Autowired
    VisitsService visitsService;

    @BeforeEach
    void clearVisits() {
        jdbc.update("DELETE FROM analytics.visits");
        visitsService.refreshVisitCache();
    }

    @Test
    void recordingAVisitRequiresTheSecret() throws Exception {
        mvc.perform(post("/api/analytics/visits/visit").contentType(MediaType.APPLICATION_JSON)
                        .content(visit("203.0.113.1", BROWSER, "example.org")))
                .andExpect(status().isUnauthorized());

        assertThat(visitRows()).isZero();
    }

    @Test
    void visitsAreCountedOncePerAddressAndProject() throws Exception {
        recordVisit("203.0.113.1", BROWSER, "example.org").andExpect(status().isOk());
        recordVisit("203.0.113.1", BROWSER, "example.org").andExpect(status().isOk()); // repeat visitor
        recordVisit("203.0.113.2", BROWSER, "example.org").andExpect(status().isOk());
        recordVisit("203.0.113.1", BROWSER, "other.example").andExpect(status().isOk());
        visitsService.refreshVisitCache();

        mvc.perform(get("/api/analytics/visits/project/example.org"))
                .andExpect(status().isOk())
                .andExpect(content().string("2"));
        mvc.perform(get("/api/analytics/visits/projects"))
                .andExpect(jsonPath("$[?(@.project == 'example.org')].totalCount").value(2))
                .andExpect(jsonPath("$[?(@.project == 'other.example')].totalCount").value(1));
    }

    @Test
    void botsAndMissingUserAgentsAreNotCounted() throws Exception {
        recordVisit("203.0.113.1", "Mozilla/5.0 (compatible; Googlebot/2.1)", "example.org").andExpect(status().isOk());
        recordVisit("203.0.113.2", "Expanse, a Palo Alto Networks company", "example.org").andExpect(status().isOk());
        recordVisit("203.0.113.3", "curl/8.5.0", "example.org").andExpect(status().isOk());
        mvc.perform(post("/api/analytics/visits/visit").header("X-SECRET", SECRET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ipAddress\":\"203.0.113.4\",\"project\":\"example.org\"}"))
                .andExpect(status().isOk());

        assertThat(visitRows()).isZero();
    }

    @Test
    void visitWithoutAddressOrProjectIsRejected() throws Exception {
        mvc.perform(post("/api/analytics/visits/visit").header("X-SECRET", SECRET).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userAgent\":\"" + BROWSER + "\"}"))
                .andExpect(status().isBadRequest());
    }

    private ResultActions recordVisit(String ip, String userAgent, String project) throws Exception {
        return mvc.perform(post("/api/analytics/visits/visit").header("X-SECRET", SECRET)
                .contentType(MediaType.APPLICATION_JSON).content(visit(ip, userAgent, project)));
    }

    private static String visit(String ip, String userAgent, String project) {
        return "{\"ipAddress\":\"%s\",\"userAgent\":\"%s\",\"project\":\"%s\"}".formatted(ip, userAgent, project);
    }

    private Integer visitRows() {
        return jdbc.queryForObject("SELECT count(*) FROM analytics.visits", Integer.class);
    }
}
