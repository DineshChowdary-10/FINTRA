package com.fintra.controller;

import com.fintra.dto.analytics.AnalyticsSummaryResponse;
import com.fintra.security.FintraUserPrincipal;
import com.fintra.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for monthly financial summaries and cashflow trends.
 */
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/summary")
    public ResponseEntity<AnalyticsSummaryResponse> summary(
            @AuthenticationPrincipal FintraUserPrincipal principal,
            @RequestParam(required = false) String monthYear
    ) {
        return ResponseEntity.ok(analyticsService.getMonthlySummary(principal.getId(), monthYear));
    }
}
