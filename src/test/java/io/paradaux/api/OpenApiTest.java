package io.paradaux.api;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OpenApiTest extends IntegrationTest {

    @Test
    void specDescribesEveryEndpoint() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Paradaux API"))
                .andExpect(jsonPath("$.paths.keys()", containsInAnyOrder(
                        "/api/analytics/visits/visit",
                        "/api/analytics/visits/project/{project}",
                        "/api/analytics/visits/projects",
                        "/api/contact",
                        "/api/geoip/lookup/{ip}",
                        "/api/geoip/lookup/{address}/{prefixLength}",
                        "/api/geoip/sync")))
                .andExpect(jsonPath("$.components.schemas.IpLookupResponse.properties.scope.enum",
                        hasItems("PUBLIC", "PRIVATE", "CARRIER_NAT", "LOOPBACK", "LINK_LOCAL", "MULTICAST", "RESERVED")))
                .andExpect(jsonPath("$.components.schemas.NetworkLookupResponse.properties", hasKey("truncated")));
    }

    @Test
    void protectedEndpointsDeclareTheSecretHeaderAndOthersDoNot() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.securitySchemes.secret.type").value("apiKey"))
                .andExpect(jsonPath("$.components.securitySchemes.secret.in").value("header"))
                .andExpect(jsonPath("$.components.securitySchemes.secret.name").value("X-SECRET"))
                .andExpect(jsonPath("$.paths['/api/geoip/sync'].post.security[0]", hasKey("secret")))
                .andExpect(jsonPath("$.paths['/api/geoip/sync'].post.responses", hasKey("401")))
                .andExpect(jsonPath("$.paths['/api/analytics/visits/visit'].post.security[0]", hasKey("secret")))
                .andExpect(jsonPath("$.paths['/api/geoip/lookup/{ip}'].get", not(hasKey("security"))))
                .andExpect(jsonPath("$.paths['/api/contact'].post", not(hasKey("security"))));
    }

    @Test
    void swaggerUiIsServed() throws Exception {
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"));
    }
}
