package com.youhuiquan.message.repository;

import com.youhuiquan.message.entity.MessageOutbox;
import com.youhuiquan.message.entity.OutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface MessageOutboxRepository extends JpaRepository<MessageOutbox, Long> {

    List<MessageOutbox> findTop100ByStatusInAndNextRetryAtBeforeOrderByIdAsc(List<OutboxStatus> statuses, LocalDateTime nextRetryAt);
}
