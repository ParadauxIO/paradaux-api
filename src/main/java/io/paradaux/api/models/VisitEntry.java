package io.paradaux.api.models;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.sql.Timestamp;

@Data
public class VisitEntry {
    @NotBlank
    private String ipAddress;
    private String userAgent;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private int id;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private Timestamp createdAt;
    @NotBlank
    private String project;
}
