package com.campusresolve.controller;

import com.campusresolve.dto.common.MessageResponse;
import com.campusresolve.dto.common.PageResponse;
import com.campusresolve.dto.notification.NotificationDto;
import com.campusresolve.security.SecurityUtils;
import com.campusresolve.service.NotificationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "Notifications")
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public PageResponse<NotificationDto> list(@RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return notificationService.mine(SecurityUtils.currentUser().getId(), page, size);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unread() {
        return Map.of("count", notificationService.unreadCount(SecurityUtils.currentUser().getId()));
    }

    @PostMapping("/{id}/read")
    public MessageResponse read(@PathVariable Long id) {
        notificationService.markRead(id, SecurityUtils.currentUser().getId());
        return MessageResponse.of("OK");
    }

    @PostMapping("/read-all")
    public MessageResponse readAll() {
        int n = notificationService.markAllRead(SecurityUtils.currentUser().getId());
        return MessageResponse.of(n + " marked as read");
    }
}
