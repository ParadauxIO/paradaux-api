package io.paradaux.api.controllers;

import io.paradaux.api.models.ContactFormRequest;
import io.paradaux.api.services.ContactService;
import io.paradaux.api.utils.IPUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/contact")
@RequiredArgsConstructor
@Tag(name = "Contact")
public class ContactController {

    private final ContactService contactService;

    @PostMapping
    @Operation(summary = "Submit the contact form",
            description = "Requires a Cloudflare Turnstile token. Answers 400 if the fields are invalid or the "
                    + "token is rejected.")
    public Mono<ResponseEntity<String>> handleContactForm(@Valid @RequestBody ContactFormRequest request,
                                                          HttpServletRequest httpRequest) {
        return contactService.processContactForm(request, IPUtils.getClientIp(httpRequest));
    }
}
