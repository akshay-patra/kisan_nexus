package com.kisannexus.notifications;

import com.kisannexus.authentication.AuthenticationFailedException;
import com.kisannexus.common.enums.NotificationChannel;
import com.kisannexus.security.AuthenticatedPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationRepository notificationRepository;

    public NotificationController(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public record NotificationItemDto(
            Long id,
            String notificationType,
            NotificationChannel channel,
            String title,
            String body,
            Instant readAt,
            Instant createdAt
    ) {
    }

    public record NotificationListResponse(
            long unreadCount,
            List<NotificationItemDto> items
    ) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<NotificationListResponse> listNotifications(Authentication authentication) {
        Long userId = requireUserId(authentication);
        List<Notification> records = notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        long unread = records.stream().filter(n -> n.getReadAt() == null).count();
        List<NotificationItemDto> items = records.stream().map(this::toDto).toList();
        return ResponseEntity.ok(new NotificationListResponse(unread, items));
    }

    @PostMapping("/{id}/read")
    @Transactional
    public ResponseEntity<NotificationItemDto> markAsRead(
            Authentication authentication,
            @PathVariable Long id
    ) {
        Long userId = requireUserId(authentication);
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Notification not found"));
        if (!notification.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You do not have access to this notification");
        }
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
            notification = notificationRepository.save(notification);
        }
        return ResponseEntity.ok(toDto(notification));
    }

    @PostMapping("/read-all")
    @Transactional
    public ResponseEntity<Map<String, Object>> markAllAsRead(Authentication authentication) {
        Long userId = requireUserId(authentication);
        List<Notification> unread = notificationRepository.findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(userId);
        Instant now = Instant.now();
        for (Notification n : unread) {
            n.setReadAt(now);
        }
        if (!unread.isEmpty()) {
            notificationRepository.saveAll(unread);
        }
        return ResponseEntity.ok(Map.of("updatedCount", unread.size()));
    }

    private Long requireUserId(Authentication authentication) {
        Object principal = authentication != null ? authentication.getPrincipal() : null;
        if (principal instanceof AuthenticatedPrincipal ap && ap.userId() != null) {
            return ap.userId();
        }
        if (principal instanceof Long userId) {
            return userId;
        }
        throw new AuthenticationFailedException("Not authenticated");
    }

    private NotificationItemDto toDto(Notification notification) {
        return new NotificationItemDto(
                notification.getId(),
                notification.getNotificationType(),
                notification.getChannel(),
                notification.getTitle(),
                notification.getBody(),
                notification.getReadAt(),
                notification.getCreatedAt()
        );
    }
}
