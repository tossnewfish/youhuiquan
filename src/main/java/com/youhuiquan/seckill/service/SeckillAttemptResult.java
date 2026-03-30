package com.youhuiquan.seckill.service;

public class SeckillAttemptResult {

    private final String orderNo;
    private final String message;

    public SeckillAttemptResult(String orderNo, String message) {
        this.orderNo = orderNo;
        this.message = message;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public String getMessage() {
        return message;
    }
}
