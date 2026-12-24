package io.paradaux.api.services.impl;

import io.paradaux.api.mappers.ContactFormMapper;
import io.paradaux.api.models.ContactFormEntry;
import io.paradaux.api.models.ContactFormRequest;
import io.paradaux.api.services.CloudflareTurnstileService;
import io.paradaux.api.services.ContactService;
import io.paradaux.api.services.DiscordService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContactServiceImpl implements ContactService {

    private final CloudflareTurnstileService turnstileService;
    private final DiscordService discordService;
    private final ContactFormMapper contactFormMapper;

    @Override
    public Mono<ResponseEntity<String>> processContactForm(ContactFormRequest request, String ipAddress) {
        ContactFormEntry entry = ContactFormEntry.of(request, ipAddress);

        return turnstileService.verifyToken(request.getCfTurnstileResponse())
                .flatMap(valid -> {
                    if (!valid) {
                        return Mono.just(ResponseEntity.badRequest().body("Turnstile validation failed."));
                    }

                    return Mono.fromRunnable(() -> contactFormMapper.insert(entry))
                            .subscribeOn(Schedulers.boundedElastic())
                            // The message is already stored; a failed notification must not
                            // tell the sender their message was lost.
                            .then(Mono.defer(() -> discordService.sendContactForm(request))
                                    .onErrorResume(e -> {
                                        log.error("Contact form saved but the Discord notification failed", e);
                                        return Mono.empty();
                                    }))
                            .then(Mono.just(ResponseEntity.ok("Message received.")));
                });
    }
}
