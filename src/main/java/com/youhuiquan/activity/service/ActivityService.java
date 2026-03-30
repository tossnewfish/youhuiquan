package com.youhuiquan.activity.service;

import com.youhuiquan.activity.dto.ActivityResponse;
import com.youhuiquan.activity.dto.CreateActivityRequest;
import com.youhuiquan.activity.entity.Activity;
import com.youhuiquan.activity.entity.ActivityStatus;
import com.youhuiquan.activity.repository.ActivityRepository;
import com.youhuiquan.common.BusinessException;
import com.youhuiquan.seckill.service.SeckillRedisService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ActivityService {

    private final ActivityRepository activityRepository;
    private final SeckillRedisService seckillRedisService;

    public ActivityService(ActivityRepository activityRepository, SeckillRedisService seckillRedisService) {
        this.activityRepository = activityRepository;
        this.seckillRedisService = seckillRedisService;
    }

    @Transactional
    public ActivityResponse create(CreateActivityRequest request) {
        if (request.getEndTime().isBefore(request.getStartTime())) {
            throw new BusinessException("endTime must be after startTime");
        }

        Activity activity = new Activity();
        activity.setTitle(request.getTitle());
        activity.setDescription(request.getDescription());
        activity.setTotalStock(request.getTotalStock());
        activity.setAvailableStock(request.getTotalStock());
        activity.setStatus(ActivityStatus.DRAFT);
        activity.setStartTime(request.getStartTime());
        activity.setEndTime(request.getEndTime());

        return toResponse(activityRepository.save(activity));
    }

    public List<ActivityResponse> listPublished() {
        return activityRepository.findByStatus(ActivityStatus.PUBLISHED).stream().map(this::toResponse).toList();
    }

    public ActivityResponse getById(Long id) {
        Activity activity = activityRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "Activity not found"));
        if (activity.getStatus() != ActivityStatus.PUBLISHED && activity.getStatus() != ActivityStatus.CLOSED) {
            throw new BusinessException(404, "Activity not found");
        }
        return toResponse(activity);
    }

    @Transactional
    public ActivityResponse publish(Long id) {
        Activity activity = activityRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "Activity not found"));

        if (activity.getStatus() == ActivityStatus.CLOSED) {
            throw new BusinessException("Closed activity cannot be published");
        }

        activity.setStatus(ActivityStatus.PUBLISHED);
        Activity saved = activityRepository.save(activity);
        seckillRedisService.preloadStock(saved.getId(), saved.getAvailableStock());
        return toResponse(saved);
    }

    @Transactional
    public ActivityResponse close(Long id) {
        Activity activity = activityRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "Activity not found"));
        activity.setStatus(ActivityStatus.CLOSED);
        return toResponse(activityRepository.save(activity));
    }

    public Activity validateOnSeckill(Long id) {
        Activity activity = activityRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "Activity not found"));

        LocalDateTime now = LocalDateTime.now();
        if (activity.getStatus() != ActivityStatus.PUBLISHED) {
            throw new BusinessException("Activity is not published");
        }
        if (now.isBefore(activity.getStartTime())) {
            throw new BusinessException("Activity is not started yet");
        }
        if (now.isAfter(activity.getEndTime())) {
            throw new BusinessException("Activity has ended");
        }
        return activity;
    }

    private ActivityResponse toResponse(Activity activity) {
        ActivityResponse response = new ActivityResponse();
        response.setId(activity.getId());
        response.setTitle(activity.getTitle());
        response.setDescription(activity.getDescription());
        response.setTotalStock(activity.getTotalStock());
        response.setAvailableStock(activity.getAvailableStock());
        response.setStatus(activity.getStatus());
        response.setStartTime(activity.getStartTime());
        response.setEndTime(activity.getEndTime());
        return response;
    }
}
