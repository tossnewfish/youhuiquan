package com.youhuiquan.message.dto;

public class OrderTimeoutEvent {

    private String orderNo;

    public OrderTimeoutEvent() {
    }

    public OrderTimeoutEvent(String orderNo) {
        this.orderNo = orderNo;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }
}
