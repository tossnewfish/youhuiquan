package com.youhuiquan.order.dto;

import com.youhuiquan.order.entity.PayResult;
import jakarta.validation.constraints.NotNull;

public class PayRequest {

    @NotNull(message = "result is required")
    private PayResult result;

    public PayResult getResult() {
        return result;
    }

    public void setResult(PayResult result) {
        this.result = result;
    }
}
