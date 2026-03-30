package com.youhuiquan.message.dto;

public class OrderCreateEvent {

    private String orderNo;
    private Long userId;
    private Long activityId;

    public OrderCreateEvent() {
    }

    public OrderCreateEvent(String orderNo, Long userId, Long activityId) {
        this.orderNo = orderNo;
        this.userId = userId;
        this.activityId = activityId;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getActivityId() {
        return activityId;
    }

    public void setActivityId(Long activityId) {
        this.activityId = activityId;
    }
}
