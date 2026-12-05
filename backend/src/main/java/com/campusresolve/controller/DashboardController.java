package com.campusresolve.controller;

import com.campusresolve.dto.dashboard.DashboardStatsDto;
import com.campusresolve.security.SecurityUtils;
import com.campusresolve.service.DashboardService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Dashboard")
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    public DashboardStatsDto stats() {
        return dashboardService.stats(SecurityUtils.currentUser());
    }
}
