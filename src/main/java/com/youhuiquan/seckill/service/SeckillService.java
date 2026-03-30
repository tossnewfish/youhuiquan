package com.youhuiquan.seckill.service;

import com.youhuiquan.activity.service.ActivityService;
import com.youhuiquan.common.BusinessException;
import com.youhuiquan.message.dto.OrderCreateEvent;
import com.youhuiquan.message.service.EventType;
import com.youhuiquan.message.service.OutboxMessageService;
import com.youhuiquan.order.repository.CouponOrderRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
public class SeckillService {

    private final ActivityService activityService;
    private final CouponOrderRepository orderRepository;
    private final SeckillRedisService seckillRedisService;
    private final OutboxMessageService outboxMessageService;

    public SeckillService(ActivityService activityService,
                          CouponOrderRepository orderRepository,
                          SeckillRedisService seckillRedisService,
                          OutboxMessageService outboxMessageService) {
        this.activityService = activityService;
        this.orderRepository = orderRepository;
        this.seckillRedisService = seckillRedisService;
        this.outboxMessageService = outboxMessageService;
    }

    public SeckillAttemptResult attempt(Long activityId, Long userId) {
        activityService.validateOnSeckill(activityId);

        if (orderRepository.existsByUserIdAndActivityId(userId, activityId)) {
            throw new BusinessException("Only one order per user is allowed in this activity");
        }

        Long luaResult = seckillRedisService.attemptReserve(activityId, userId);
        if (luaResult == null) {
            throw new BusinessException("Seckill failed, please retry");
        }
        if (luaResult == -1L) {
            throw new BusinessException("Stock sold out");
        }
        if (luaResult == -2L) {
            throw new BusinessException("Only one order per user is allowed in this activity");
        }

        String orderNo = generateOrderNo();
        try {
            outboxMessageService.saveAndTrySend(
                    EventType.ORDER_CREATE,
                    new OrderCreateEvent(orderNo, userId, activityId)
            );
        } catch (Exception e) {
            seckillRedisService.rollbackReserve(activityId, userId);
            throw new BusinessException("Create order event failed, please retry");
        }

        return new SeckillAttemptResult(orderNo, "Order is being created");
    }

    private String generateOrderNo() {
        String timePart = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return "OD" + timePart + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}
