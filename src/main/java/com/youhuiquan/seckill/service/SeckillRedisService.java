package com.youhuiquan.seckill.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SeckillRedisService {

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> attemptScript;

    public SeckillRedisService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.attemptScript = new DefaultRedisScript<>();
        this.attemptScript.setLocation(new ClassPathResource("lua/seckill_attempt.lua"));
        this.attemptScript.setResultType(Long.class);
    }

    public Long attemptReserve(Long activityId, Long userId) {
        return redisTemplate.execute(
                attemptScript,
                List.of(stockKey(activityId), userSetKey(activityId)),
                String.valueOf(userId)
        );
    }

    public void preloadStock(Long activityId, int stock) {
        redisTemplate.opsForValue().set(stockKey(activityId), String.valueOf(stock));
        redisTemplate.delete(userSetKey(activityId));
    }

    public void rollbackReserve(Long activityId, Long userId) {
        redisTemplate.opsForValue().increment(stockKey(activityId));
        redisTemplate.opsForSet().remove(userSetKey(activityId), String.valueOf(userId));
    }

    public void releaseAfterCancel(Long activityId, Long userId) {
        rollbackReserve(activityId, userId);
    }

    public static String stockKey(Long activityId) {
        return "seckill:stock:" + activityId;
    }

    public static String userSetKey(Long activityId) {
        return "seckill:users:" + activityId;
    }
}
