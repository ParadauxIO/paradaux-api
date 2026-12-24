package io.paradaux.api;

import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rate limiting and health probes, as seen from outside. */
class RequestGuardsTest extends IntegrationTest {

    @Test
    void requestsOverTheLimitGet429() throws Exception {
        when(rateLimitingService.isAllowed("203.0.113.9")).thenReturn(false);

        mvc.perform(get("/api/analytics/visits/projects").header("X-Forwarded-For", "203.0.113.9"))
                .andExpect(status().isTooManyRequests());
        mvc.perform(get("/api/analytics/visits/projects").header("X-Forwarded-For", "203.0.113.10"))
                .andExpect(status().isOk());
    }

    @Test
    void aForgedForwardedForEntryCannotDodgeTheLimit() throws Exception {
        when(rateLimitingService.isAllowed("203.0.113.9")).thenReturn(false);

        // the caller prepends a made-up address; the gateway appends the real one
        mvc.perform(get("/api/analytics/visits/projects").header("X-Forwarded-For", "10.0.0.1, 203.0.113.9"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void callersWithTheSecretAreNotRateLimited() throws Exception {
        when(rateLimitingService.isAllowed(anyString())).thenReturn(false);

        mvc.perform(get("/api/analytics/visits/projects").header("X-SECRET", SECRET))
                .andExpect(status().isOk());
        verify(rateLimitingService, never()).isAllowed(anyString());
    }

    @Test
    void readinessReflectsTheDatabaseButLivenessDoesNot() throws Exception {
        mvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.readinessState.status").value("UP"))
                .andExpect(jsonPath("$.components.db.status").value("UP"));
        // a database outage must not get the pod restarted
        mvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.db").doesNotExist());
    }
}
