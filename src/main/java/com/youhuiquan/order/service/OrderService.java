package com.youhuiquan.order.service;

import com.youhuiquan.activity.repository.ActivityRepository;
import com.youhuiquan.common.BusinessException;
import com.youhuiquan.message.dto.OrderCreateEvent;
import com.youhuiquan.message.dto.OrderTimeoutEvent;
import com.youhuiquan.message.service.EventType;
import com.youhuiquan.message.service.OutboxMessageService;
import com.youhuiquan.order.dto.OrderResponse;
import com.youhuiquan.order.entity.CouponOrder;
import com.youhuiquan.order.entity.OrderStatus;
import com.youhuiquan.order.entity.PayResult;
import com.youhuiquan.order.repository.CouponOrderRepository;
import com.youhuiquan.seckill.service.SeckillRedisService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class OrderService {

    private final CouponOrderRepository orderRepository;
    private final ActivityRepository activityRepository;
    private final SeckillRedisService seckillRedisService;
    private final OutboxMessageService outboxMessageService;

    public OrderService(CouponOrderRepository orderRepository,
                        ActivityRepository activityRepository,
                        SeckillRedisService seckillRedisService,
                        OutboxMessageService outboxMessageService) {
        this.orderRepository = orderRepository;
        this.activityRepository = activityRepository;
        this.seckillRedisService = seckillRedisService;
        this.outboxMessageService = outboxMessageService;
    }

    @Transactional
    public void handleOrderCreate(OrderCreateEvent event) {
        if (orderRepository.findByOrderNo(event.getOrderNo()).isPresent()) {
            return;
        }

        if (orderRepository.existsByUserIdAndActivityId(event.getUserId(), event.getActivityId())) {
            seckillRedisService.rollbackReserve(event.getActivityId(), event.getUserId());
            return;
        }

        int updated = activityRepository.decreaseStock(event.getActivityId());
        if (updated == 0) {
            seckillRedisService.rollbackReserve(event.getActivityId(), event.getUserId());
            return;
        }

        try {
            CouponOrder order = new CouponOrder();
            order.setOrderNo(event.getOrderNo());
            order.setUserId(event.getUserId());
            order.setActivityId(event.getActivityId());
            order.setStatus(OrderStatus.UNPAID);
            orderRepository.saveAndFlush(order);
        } catch (DataIntegrityViolationException e) {
            activityRepository.increaseStock(event.getActivityId());
            seckillRedisService.rollbackReserve(event.getActivityId(), event.getUserId());
            return;
        }

        outboxMessageService.saveAndTrySend(
                EventType.ORDER_TIMEOUT_DELAY,
                new OrderTimeoutEvent(event.getOrderNo())
        );
    }

    @Transactional
    public void handleOrderTimeout(OrderTimeoutEvent event) {
        CouponOrder order = orderRepository.findByOrderNo(event.getOrderNo()).orElse(null);
        if (order == null) {
            return;
        }

        if (order.getStatus() != OrderStatus.UNPAID) {
            return;
        }

        order.setStatus(OrderStatus.CANCELED);
        order.setCanceledAt(LocalDateTime.now());
        orderRepository.save(order);

        activityRepository.increaseStock(order.getActivityId());
        seckillRedisService.releaseAfterCancel(order.getActivityId(), order.getUserId());
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(String orderNo, Long requesterId, boolean admin) {
        CouponOrder order = orderRepository.findByOrderNo(orderNo)
                .orElseThrow(() -> new BusinessException(404, "Order not found"));

        if (!admin && !order.getUserId().equals(requesterId)) {
            throw new BusinessException(403, "No permission to access this order");
        }

        return toResponse(order);
    }

    @Transactional
    public OrderResponse pay(String orderNo, Long requesterId, boolean admin, PayResult result) {
        CouponOrder order = orderRepository.findByOrderNo(orderNo)
                .orElseThrow(() -> new BusinessException(404, "Order not found"));

        if (!admin && !order.getUserId().equals(requesterId)) {
            throw new BusinessException(403, "No permission to pay this order");
        }

        if (order.getStatus() == OrderStatus.PAID) {
            return toResponse(order);
        }
        if (order.getStatus() == OrderStatus.CANCELED) {
            throw new BusinessException("Order already canceled");
        }

        if (result == PayResult.FAIL) {
            order.setPayResult(PayResult.FAIL);
            return toResponse(orderRepository.save(order));
        }

        order.setStatus(OrderStatus.PAID);
        order.setPayResult(PayResult.SUCCESS);
        order.setPaidAt(LocalDateTime.now());
        return toResponse(orderRepository.save(order));
    }

    private OrderResponse toResponse(CouponOrder order) {
        OrderResponse response = new OrderResponse();
        response.setOrderNo(order.getOrderNo());
        response.setUserId(order.getUserId());
        response.setActivityId(order.getActivityId());
        response.setStatus(order.getStatus());
        response.setPayResult(order.getPayResult());
        response.setCreatedAt(order.getCreatedAt());
        response.setPaidAt(order.getPaidAt());
        response.setCanceledAt(order.getCanceledAt());
        return response;
    }
}
