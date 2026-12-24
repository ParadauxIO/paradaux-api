package io.paradaux.api.models;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Limits mirror api.contact_form_responses (VARCHAR(255) columns). */
@Data
public class ContactFormRequest {
    @NotBlank
    @Size(max = 255)
    private String name;

    @NotBlank
    @Email
    @Size(max = 255)
    private String email;

    @NotBlank
    @Size(max = 255)
    private String subject;

    @NotBlank
    @Size(max = 5000)
    private String message;

    @NotBlank
    private String cfTurnstileResponse;
}
