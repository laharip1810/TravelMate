package com.travelmate.service;

import com.travelmate.dto.CommonDtos.PageResponse;
import com.travelmate.dto.MiscDtos.NotificationDto;
import com.travelmate.entity.Notification;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.NotificationType;
import com.travelmate.exception.NotFoundException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.NotificationRepository;
import com.travelmate.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    @Transactional
    public void notify(User user, NotificationType type, String title, String message, String link,
                       String referenceType, Long referenceId) {
        Notification n = new Notification();
        n.setUser(user);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message.length() > 1000 ? message.substring(0, 997) + "..." : message);
        n.setLink(link);
        n.setReferenceType(referenceType);
        n.setReferenceId(referenceId);
        notificationRepository.save(n);
    }

    @Transactional
    public void notifyUserId(Long userId, NotificationType type, String title, String message, String link,
                             String referenceType, Long referenceId) {
        userRepository.findById(userId).ifPresent(u -> notify(u, type, title, message, link, referenceType, referenceId));
    }

    /** Creates the notification only if one of the same type/reference does not already exist (for reminders). */
    @Transactional
    public boolean notifyOnce(User user, NotificationType type, String title, String message, String link,
                              String referenceType, Long referenceId) {
        if (notificationRepository.existsByUserIdAndTypeAndReferenceTypeAndReferenceId(user.getId(), type,
                referenceType, referenceId)) {
            return false;
        }
        notify(user, type, title, message, link, referenceType, referenceId);
        return true;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> list(Long userId, boolean unreadOnly, int page, int size) {
        PageRequest pr = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        var result = unreadOnly ? notificationRepository.findByUserIdAndReadFalseOrderByCreatedAtDesc(userId, pr)
                : notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pr);
        return PageResponse.of(result, DtoMapper::toNotificationDto);
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> latest(Long userId, int count) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, count))
                .map(DtoMapper::toNotificationDto).getContent();
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public NotificationDto markRead(Long userId, Long id, boolean read) {
        Notification n = notificationRepository.findById(id)
                .filter(x -> x.getUser().getId().equals(userId))
                .orElseThrow(() -> NotFoundException.of("Notification", id));
        n.setRead(read);
        return DtoMapper.toNotificationDto(n);
    }

    @Transactional
    public int markAllRead(Long userId) {
        return notificationRepository.markAllRead(userId);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        Notification n = notificationRepository.findById(id)
                .filter(x -> x.getUser().getId().equals(userId))
                .orElseThrow(() -> NotFoundException.of("Notification", id));
        notificationRepository.delete(n);
    }
}
