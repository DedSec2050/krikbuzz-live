
package com.krikbuzz.krikbuzz_live.chat.repository;

import com.krikbuzz.krikbuzz_live.chat.entity.ChatMessage;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ChatMessageRepository
        extends JpaRepository<ChatMessage, UUID> {

    List<ChatMessage> findByMatch_IdOrderByCreatedAtAsc(UUID matchId);

    List<ChatMessage> findByMatch_IdOrderByCreatedAtAsc(
            UUID matchId,
            Pageable pageable
    );

    Page<ChatMessage> findByMatch_IdOrderByCreatedAtDescIdDesc(
			UUID matchId,
			Pageable pageable
	);
}
