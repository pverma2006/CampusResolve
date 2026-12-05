package com.campusresolve.repository;

import com.campusresolve.entity.FacultyConnectMessage;
import com.campusresolve.entity.enums.SenderSide;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface FacultyConnectMessageRepository extends JpaRepository<FacultyConnectMessage, Long> {

    List<FacultyConnectMessage> findByThread_IdOrderByCreatedAtAsc(Long threadId);

    /** Unread messages in a thread sent by the other side. */
    long countByThread_IdAndSenderSideAndReadAtIsNull(Long threadId, SenderSide senderSide);

    @Modifying
    @Query("""
            update FacultyConnectMessage m set m.readAt = :now
            where m.thread.id = :threadId and m.senderSide = :fromSide and m.readAt is null
            """)
    int markRead(@Param("threadId") Long threadId,
                 @Param("fromSide") SenderSide fromSide,
                 @Param("now") Instant now);
}
