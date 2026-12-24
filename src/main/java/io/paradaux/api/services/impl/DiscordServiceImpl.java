package io.paradaux.api.services.impl;

import io.paradaux.api.models.ContactFormRequest;
import io.paradaux.api.services.DiscordService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DiscordServiceImpl implements DiscordService {

    /** Discord rejects messages whose content exceeds 2000 characters. */
    static final int MAX_CONTENT_LENGTH = 2000;
    /** Discord rejects embeds whose description exceeds 4096 characters. */
    static final int MAX_EMBED_DESCRIPTION_LENGTH = 4096;

    /** Never let submitted text ping @everyone, roles or users. */
    private static final Map<String, Object> NO_MENTIONS = Map.of("parse", List.of());

    private final WebClient webClient;
    private final String webhookPath;

    public DiscordServiceImpl(WebClient.Builder webClientBuilder, @Value("${discord.webhook}") String webhookUrl) {
        this.webClient = webClientBuilder.baseUrl("https://discord.com/api/webhooks").build();
        this.webhookPath = webhookUrl.replace("https://discord.com/api/webhooks", "");
    }

    public Mono<Void> sendContactForm(ContactFormRequest request) {
        String content = String.format(
                """
                **New Contact Form Submission:**
                **Name:** %s
                **Email:** %s
                **Subject:** %s
                **Message:** %s
                """,
                request.getName(),
                request.getEmail(),
                request.getSubject(),
                request.getMessage()
        );

        Map<String, Object> body = new HashMap<>();
        // The full message is in the database; Discord only gets what fits.
        body.put("content", truncate(content, MAX_CONTENT_LENGTH));
        body.put("allowed_mentions", NO_MENTIONS);

        return webClient.post()
                .uri(webhookPath)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(Void.class);
    }

    @Override
    public void sendMessage(String title, String description, Map<String, String> fields) {
        Map<String, Object> embed = getEmbed(title, truncate(description, MAX_EMBED_DESCRIPTION_LENGTH), fields);

        Map<String, Object> body = new HashMap<>();
        body.put("embeds", List.of(embed));
        body.put("allowed_mentions", NO_MENTIONS);

        webClient.post()
                .uri(webhookPath)
                .bodyValue(body)
                .retrieve()
                .toBodilessEntity()
                .block(); // blocking call
    }

    static String truncate(String text, int maxLength) {
        if (text == null || text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength - 1) + "…";
    }

    private static Map<String, Object> getEmbed(String title, String description, Map<String, String> fields) {
        List<Map<String, Object>> embedFields = new ArrayList<>();

        for (Map.Entry<String, String> entry : fields.entrySet()) {
            Map<String, Object> field = new HashMap<>();
            field.put("name", entry.getKey());
            field.put("value", entry.getValue());
            field.put("inline", false);
            embedFields.add(field);
        }

        Map<String, Object> embed = new HashMap<>();
        embed.put("title", title);
        embed.put("description", description);
        embed.put("color", 0x3498DB);
        embed.put("fields", embedFields);
        return embed;
    }
}
