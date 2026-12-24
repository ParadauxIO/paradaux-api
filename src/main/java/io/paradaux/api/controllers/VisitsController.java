package io.paradaux.api.controllers;

import io.paradaux.api.models.VisitCountEntry;
import io.paradaux.api.models.VisitEntry;
import io.paradaux.api.models.annotations.ProtectedRoute;
import io.paradaux.api.services.VisitsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/analytics/visits")
@Tag(name = "Visits", description = "Unique-visitor counters per project")
public class VisitsController {

    private final VisitsService visitsService;

    public VisitsController(VisitsService visitsService) {
        this.visitsService = visitsService;
    }

    @ProtectedRoute
    @PostMapping("/visit")
    @Operation(summary = "Record a visit",
            description = "Counted once per address and project. Visits from known bots and crawlers are ignored.")
    public void insertVisit(@Valid @RequestBody VisitEntry visit) {
        visitsService.insertVisit(visit);
    }

    @GetMapping("/project/{project}")
    @Operation(summary = "Visit count for one project", description = "Refreshed every five minutes.")
    public Integer getVisitCountByProject(@PathVariable String project) {
        return visitsService.getVisitCount(project);
    }

    @GetMapping("/projects")
    @Operation(summary = "Visit counts for every project", description = "Refreshed every five minutes.")
    public List<VisitCountEntry> getVisitCountsForProjects() {
        return visitsService.getVisitCountsForProjects();
    }
}
