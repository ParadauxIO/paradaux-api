package io.paradaux.api.controllers;

import io.paradaux.api.models.ContactFormRequest;
import io.paradaux.api.services.ContactService;
import io.paradaux.api.utils.IPUtils;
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
public class ContactController {

    private final ContactService contactService;

    @PostMapping
    public Mono<ResponseEntity<String>> handleContactForm(@Valid @RequestBody ContactFormRequest request,
                                                          HttpServletRequest httpRequest) {
        return contactService.processContactForm(request, IPUtils.getClientIp(httpRequest));
    }
}
