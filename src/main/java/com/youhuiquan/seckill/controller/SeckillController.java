package com.youhuiquan.seckill.controller;

import com.youhuiquan.common.api.ApiResponse;
import com.youhuiquan.seckill.service.SeckillAttemptResult;
import com.youhuiquan.seckill.service.SeckillService;
import com.youhuiquan.security.SecurityUtils;
import com.youhuiquan.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/seckill")
public class SeckillController {

    private final SeckillService seckillService;

    public SeckillController(SeckillService seckillService) {
        this.seckillService = seckillService;
    }

    @PostMapping("/{activityId}/attempt")
    public ApiResponse<SeckillAttemptResult> attempt(@PathVariable Long activityId, Authentication authentication) {
        UserPrincipal principal = SecurityUtils.principal(authentication);
        return ApiResponse.ok(seckillService.attempt(activityId, principal.getUserId()));
    }
}
