package com.youhuiquan.order.controller;

import com.youhuiquan.common.api.ApiResponse;
import com.youhuiquan.order.dto.OrderResponse;
import com.youhuiquan.order.dto.PayRequest;
import com.youhuiquan.order.service.OrderService;
import com.youhuiquan.security.SecurityUtils;
import com.youhuiquan.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/{orderNo}")
    public ApiResponse<OrderResponse> getOrder(@PathVariable String orderNo, Authentication authentication) {
        UserPrincipal principal = SecurityUtils.principal(authentication);
        return ApiResponse.ok(orderService.getOrder(orderNo, principal.getUserId(), SecurityUtils.isAdmin(principal)));
    }

    @PostMapping("/{orderNo}/pay")
    public ApiResponse<OrderResponse> pay(@PathVariable String orderNo,
                                          @Valid @RequestBody PayRequest request,
                                          Authentication authentication) {
        UserPrincipal principal = SecurityUtils.principal(authentication);
        return ApiResponse.ok("Pay operation finished",
                orderService.pay(orderNo, principal.getUserId(), SecurityUtils.isAdmin(principal), request.getResult()));
    }
}
