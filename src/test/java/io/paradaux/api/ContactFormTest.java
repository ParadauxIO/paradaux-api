package io.paradaux.api;

import io.paradaux.api.models.ContactFormRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import reactor.core.publisher.Mono;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ContactFormTest extends IntegrationTest {

    private static final String VALID = """
            {"name":"Ada","email":"ada@example.org","subject":"Hello","message":"Hi there","cfTurnstileResponse":"token"}""";

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM api.contact_form_responses");
        when(turnstileService.verifyToken("token")).thenReturn(Mono.just(true));
        when(discordService.sendContactForm(any())).thenReturn(Mono.empty());
    }

    @Test
    void validSubmissionIsStoredWithTheSenderAddressAndForwardedToDiscord() throws Exception {
        submit(VALID, "198.51.100.200, 203.0.113.50")
                .andExpect(status().isOk())
                .andExpect(content().string("Message received."));

        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM api.contact_form_responses");
        assertThat(row).containsEntry("name", "Ada").containsEntry("email", "ada@example.org")
                .containsEntry("subject", "Hello").containsEntry("message", "Hi there")
                // the entry appended by the gateway, not the caller-supplied one
                .containsEntry("ip_address", "203.0.113.50");
        verify(discordService).sendContactForm(any(ContactFormRequest.class));
    }

    @Test
    void submissionIsStillAcceptedWhenDiscordIsDown() throws Exception {
        when(discordService.sendContactForm(any())).thenReturn(Mono.error(new IllegalStateException("discord down")));

        submit(VALID, "203.0.113.50").andExpect(status().isOk());

        assertThat(storedRows()).isEqualTo(1);
    }

    @Test
    void failedTurnstileCheckStoresAndSendsNothing() throws Exception {
        when(turnstileService.verifyToken("token")).thenReturn(Mono.just(false));

        submit(VALID, "203.0.113.50").andExpect(status().isBadRequest());

        assertThat(storedRows()).isZero();
        verify(discordService, never()).sendContactForm(any());
    }

    @Test
    void invalidSubmissionsAreRejectedBeforeAnyOutboundCall() throws Exception {
        String[] invalid = {
                "{}",
                VALID.replace("ada@example.org", "not-an-email"),
                VALID.replace("\"Hello\"", "\"\""),
                VALID.replace("Hi there", "x".repeat(5001)),
                VALID.replace("\"name\":\"Ada\"", "\"name\":\"" + "x".repeat(256) + "\""),
                VALID.replace(",\"cfTurnstileResponse\":\"token\"", ""),
        };
        for (String body : invalid) {
            mvc.perform(post("/api/contact").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }

        assertThat(storedRows()).isZero();
        verifyNoInteractions(turnstileService, discordService);
    }

    private ResultActions submit(String body, String forwardedFor) throws Exception {
        MvcResult started = mvc.perform(post("/api/contact").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Forwarded-For", forwardedFor).content(body))
                .andExpect(request().asyncStarted())
                .andReturn();
        return mvc.perform(asyncDispatch(started));
    }

    private Integer storedRows() {
        return jdbc.queryForObject("SELECT count(*) FROM api.contact_form_responses", Integer.class);
    }
}
