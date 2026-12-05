package com.campusresolve.service;

import com.campusresolve.dto.common.PageResponse;
import com.campusresolve.dto.notification.NotificationDto;
import com.campusresolve.entity.Complaint;
import com.campusresolve.entity.Notification;
import com.campusresolve.entity.User;
import com.campusresolve.entity.enums.NotificationType;
import com.campusresolve.exception.ApiException;
import com.campusresolve.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public void notify(User user, Complaint complaint, NotificationType type, String title, String message) {
        if (user == null) return;
        notificationRepository.save(Notification.builder()
                .user(user)
                .complaint(complaint)
                .type(type)
                .title(cut(title, 200))
                .message(cut(message, 1000))
                .build());
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> mine(Long userId, int page, int size) {
        return PageResponse.of(notificationRepository.findByUser_IdOrderByCreatedAtDesc(userId,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100))), NotificationDto::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByUser_IdAndReadFalse(userId);
    }

    @Transactional
    public void markRead(Long id, Long userId) {
        Notification n = notificationRepository.findById(id)
                .filter(x -> x.getUser().getId().equals(userId))
                .orElseThrow(() -> ApiException.notFound("Notification not found"));
        n.setRead(true);
    }

    @Transactional
    public int markAllRead(Long userId) {
        return notificationRepository.markAllRead(userId);
    }

    private static String cut(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
