package io.paradaux.api.services.impl;

import io.paradaux.api.models.ContactFormRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.reactive.MockClientHttpRequest;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class DiscordServiceImplTest {

    private final AtomicReference<ClientRequest> sent = new AtomicReference<>();
    private final DiscordServiceImpl discord = new DiscordServiceImpl(
            WebClient.builder().exchangeFunction(request -> {
                sent.set(request);
                return Mono.just(ClientResponse.create(HttpStatus.NO_CONTENT).build());
            }),
            "https://discord.com/api/webhooks/123/token");

    @Test
    void contactFormIsPostedToTheWebhookWithMentionsDisabled() {
        discord.sendContactForm(form("@everyone look at this")).block();

        assertThat(sent.get().url()).hasToString("https://discord.com/api/webhooks/123/token");
        JsonNode body = sentBody();
        assertThat(body.get("content").asString()).contains("Ada", "ada@example.org", "Hello", "@everyone look at this");
        // without this Discord would ping the whole server
        assertThat(body.get("allowed_mentions").get("parse").isArray()).isTrue();
        assertThat(body.get("allowed_mentions").get("parse")).isEmpty();
    }

    @Test
    void longMessagesAreCutToDiscordsContentLimit() {
        discord.sendContactForm(form("x".repeat(5000))).block();

        String content = sentBody().get("content").asString();
        assertThat(content).hasSize(2000).endsWith("…").startsWith("**New Contact Form Submission:**");
    }

    @Test
    void embedsCarryTitleAndDescriptionWithMentionsDisabled() {
        discord.sendMessage("Sync failed", "@here boom", Map.of());

        JsonNode body = sentBody();
        assertThat(body.get("embeds").get(0).get("title").asString()).isEqualTo("Sync failed");
        assertThat(body.get("embeds").get(0).get("description").asString()).isEqualTo("@here boom");
        assertThat(body.get("allowed_mentions").get("parse")).isEmpty();
    }

    private static ContactFormRequest form(String message) {
        ContactFormRequest request = new ContactFormRequest();
        request.setName("Ada");
        request.setEmail("ada@example.org");
        request.setSubject("Hello");
        request.setMessage(message);
        return request;
    }

    private JsonNode sentBody() {
        MockClientHttpRequest raw = new MockClientHttpRequest(sent.get().method(), sent.get().url());
        sent.get().writeTo(raw, ExchangeStrategies.withDefaults()).block();
        return JsonMapper.builder().build().readTree(raw.getBodyAsString().block());
    }
}
