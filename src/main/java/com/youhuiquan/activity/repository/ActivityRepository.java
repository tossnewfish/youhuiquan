package com.youhuiquan.activity.repository;

import com.youhuiquan.activity.entity.Activity;
import com.youhuiquan.activity.entity.ActivityStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ActivityRepository extends JpaRepository<Activity, Long> {

    List<Activity> findByStatus(ActivityStatus status);

    @Query("select a from Activity a where a.status=:status and a.startTime<=:now and a.endTime>=:now")
    List<Activity> findActive(@Param("status") ActivityStatus status, @Param("now") LocalDateTime now);

    @Modifying
    @Query("update Activity a set a.availableStock = a.availableStock - 1 where a.id = :id and a.availableStock > 0")
    int decreaseStock(@Param("id") Long id);

    @Modifying
    @Query("update Activity a set a.availableStock = a.availableStock + 1 where a.id = :id")
    int increaseStock(@Param("id") Long id);
}
