package io.paradaux.api.models;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.sql.Timestamp;

@Data
public class VisitEntry {
    @NotBlank
    private String ipAddress;
    private String userAgent;
    private int id;
    private Timestamp createdAt;
    @NotBlank
    private String project;
}
