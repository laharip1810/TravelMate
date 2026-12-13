package com.travelmate.repository;

import com.travelmate.entity.AIMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AIMessageRepository extends JpaRepository<AIMessage, Long> {
    List<AIMessage> findByConversationIdOrderByCreatedAtAscIdAsc(Long conversationId);
}
