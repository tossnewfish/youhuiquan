package com.youhuiquan.order.repository;

import com.youhuiquan.order.entity.CouponOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CouponOrderRepository extends JpaRepository<CouponOrder, Long> {

    Optional<CouponOrder> findByOrderNo(String orderNo);

    boolean existsByUserIdAndActivityId(Long userId, Long activityId);
}
