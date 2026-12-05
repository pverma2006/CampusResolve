package com.campusresolve.service;

import com.campusresolve.dto.connect.CreateThreadRequest;
import com.campusresolve.dto.connect.MessageDto;
import com.campusresolve.dto.connect.SendMessageRequest;
import com.campusresolve.dto.connect.ThreadDto;
import com.campusresolve.entity.FacultyConnectMessage;
import com.campusresolve.entity.FacultyConnectThread;
import com.campusresolve.entity.User;
import com.campusresolve.entity.enums.NotificationType;
import com.campusresolve.entity.enums.Role;
import com.campusresolve.entity.enums.SenderSide;
import com.campusresolve.entity.enums.ThreadStatus;
import com.campusresolve.exception.ApiException;
import com.campusresolve.repository.FacultyConnectMessageRepository;
import com.campusresolve.repository.FacultyConnectThreadRepository;
import com.campusresolve.repository.UserRepository;
import com.campusresolve.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

/**
 * Anonymous student <-> faculty messaging. The faculty side only ever sees a random
 * per-thread alias; no student id, name, roll number or email leaves this service for them.
 */
@Service
@RequiredArgsConstructor
public class FacultyConnectService {

    private final FacultyConnectThreadRepository threadRepository;
    private final FacultyConnectMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final SecureRandom random = new SecureRandom();

    @Transactional(readOnly = true)
    public List<ThreadDto> threads(UserPrincipal me) {
        if (me.getRole() == Role.STUDENT) {
            return threadRepository.findByStudent_IdOrderByLastMessageAtDesc(me.getId()).stream()
                    .map(t -> new ThreadDto(t.getId(), t.getSubject(), t.getStatus(),
                            t.getFaculty().getFullName(), t.getFaculty().getDesignation(),
                            messageRepository.countByThread_IdAndSenderSideAndReadAtIsNull(t.getId(), SenderSide.FACULTY),
                            t.getCreatedAt(), t.getLastMessageAt()))
                    .toList();
        }
        requireFacultySide(me);
        return threadRepository.findByFaculty_IdOrderByLastMessageAtDesc(me.getId()).stream()
                .map(t -> new ThreadDto(t.getId(), t.getSubject(), t.getStatus(), t.getStudentAlias(), null,
                        messageRepository.countByThread_IdAndSenderSideAndReadAtIsNull(t.getId(), SenderSide.STUDENT),
                        t.getCreatedAt(), t.getLastMessageAt()))
                .toList();
    }

    @Transactional
    public ThreadDto create(CreateThreadRequest req, UserPrincipal me) {
        if (me.getRole() != Role.STUDENT) throw ApiException.forbidden("Only students can start a Faculty Connect conversation");
        User faculty = userRepository.findById(req.facultyId())
                .filter(u -> u.isActive() && (u.getRole() == Role.FACULTY || u.getRole() == Role.HOD))
                .orElseThrow(() -> ApiException.badRequest("Please choose a valid faculty member"));
        Instant now = Instant.now();
        FacultyConnectThread t = threadRepository.save(FacultyConnectThread.builder()
                .student(userRepository.getReferenceById(me.getId()))
                .faculty(faculty)
                .studentAlias(newAlias())
                .subject(req.subject().trim())
                .lastMessageAt(now)
                .build());
        messageRepository.save(FacultyConnectMessage.builder()
                .thread(t).senderSide(SenderSide.STUDENT).body(req.message().trim()).build());
        notificationService.notify(faculty, null, NotificationType.NEW_MESSAGE,
                "New anonymous message from " + t.getStudentAlias(), t.getSubject());
        return new ThreadDto(t.getId(), t.getSubject(), t.getStatus(), faculty.getFullName(), faculty.getDesignation(),
                0, t.getCreatedAt(), t.getLastMessageAt());
    }

    @Transactional
    public List<MessageDto> messages(Long threadId, UserPrincipal me) {
        FacultyConnectThread t = loadParticipant(threadId, me);
        SenderSide mine = side(me);
        SenderSide other = mine == SenderSide.STUDENT ? SenderSide.FACULTY : SenderSide.STUDENT;
        messageRepository.markRead(t.getId(), other, Instant.now());
        return messageRepository.findByThread_IdOrderByCreatedAtAsc(t.getId()).stream()
                .map(m -> MessageDto.from(m, mine)).toList();
    }

    @Transactional
    public MessageDto send(Long threadId, SendMessageRequest req, UserPrincipal me) {
        FacultyConnectThread t = loadParticipant(threadId, me);
        if (t.getStatus() == ThreadStatus.CLOSED) throw ApiException.badRequest("This conversation is closed");
        SenderSide mine = side(me);
        FacultyConnectMessage m = messageRepository.save(FacultyConnectMessage.builder()
                .thread(t).senderSide(mine).body(req.body().trim()).build());
        t.setLastMessageAt(Instant.now());
        if (mine == SenderSide.STUDENT) {
            notificationService.notify(t.getFaculty(), null, NotificationType.NEW_MESSAGE,
                    "New message from " + t.getStudentAlias(), t.getSubject());
        } else {
            notificationService.notify(t.getStudent(), null, NotificationType.NEW_MESSAGE,
                    "Reply from " + t.getFaculty().getFullName(), t.getSubject());
        }
        return MessageDto.from(m, mine);
    }

    @Transactional
    public void close(Long threadId, UserPrincipal me) {
        loadParticipant(threadId, me).setStatus(ThreadStatus.CLOSED);
    }

    private FacultyConnectThread loadParticipant(Long id, UserPrincipal me) {
        FacultyConnectThread t = threadRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Conversation not found"));
        boolean ok = me.getRole() == Role.STUDENT
                ? t.getStudent().getId().equals(me.getId())
                : (me.getRole() == Role.FACULTY || me.getRole() == Role.HOD) && t.getFaculty().getId().equals(me.getId());
        if (!ok) throw ApiException.notFound("Conversation not found");
        return t;
    }

    private static SenderSide side(UserPrincipal me) {
        return me.getRole() == Role.STUDENT ? SenderSide.STUDENT : SenderSide.FACULTY;
    }

    private static void requireFacultySide(UserPrincipal me) {
        if (me.getRole() != Role.FACULTY && me.getRole() != Role.HOD) {
            throw ApiException.forbidden("Faculty Connect is for students and faculty");
        }
    }

    private String newAlias() {
        for (int i = 0; i < 20; i++) {
            byte[] b = new byte[2];
            random.nextBytes(b);
            String alias = "Student #" + HexFormat.of().withUpperCase().formatHex(b);
            if (!threadRepository.existsByStudentAlias(alias)) return alias;
        }
        byte[] b = new byte[4];
        random.nextBytes(b);
        return "Student #" + HexFormat.of().withUpperCase().formatHex(b);
    }
}
