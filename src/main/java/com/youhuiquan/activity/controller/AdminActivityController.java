package com.youhuiquan.activity.controller;

import com.youhuiquan.activity.dto.ActivityResponse;
import com.youhuiquan.activity.dto.CreateActivityRequest;
import com.youhuiquan.activity.service.ActivityService;
import com.youhuiquan.common.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/activities")
@PreAuthorize("hasRole('ADMIN')")
public class AdminActivityController {

    private final ActivityService activityService;

    public AdminActivityController(ActivityService activityService) {
        this.activityService = activityService;
    }

    @PostMapping
    public ApiResponse<ActivityResponse> create(@Valid @RequestBody CreateActivityRequest request) {
        return ApiResponse.ok("Activity created", activityService.create(request));
    }

    @PostMapping("/{id}/publish")
    public ApiResponse<ActivityResponse> publish(@PathVariable Long id) {
        return ApiResponse.ok("Activity published", activityService.publish(id));
    }

    @PostMapping("/{id}/close")
    public ApiResponse<ActivityResponse> close(@PathVariable Long id) {
        return ApiResponse.ok("Activity closed", activityService.close(id));
    }
}
