package com.campusmate.service;

import com.campusmate.exception.NotFoundException;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Notification;
import com.campusmate.model.enums.NotificationType;
import com.campusmate.repository.Repositories;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Creates and reads in-app notifications. */
public class NotificationService {
    private final Repositories repos;

    public NotificationService(Repositories repos) { this.repos = repos; }

    public void notify(String userId, NotificationType type, String title, String message, String link) {
        notifyMany(List.of(userId), type, title, message, link);
    }

    public void notifyMany(Collection<String> userIds, NotificationType type, String title, String message, String link) {
        List<Notification> list = new ArrayList<>();
        for (String id : new HashSet<>(userIds)) list.add(build(id, type, title, message, link, null));
        repos.notifications.saveAll(list);
    }

    /** Creates the notification only if one with the same key does not exist yet. Returns true if created. */
    public boolean notifyOnce(String userId, NotificationType type, String title, String message, String link, String dedupeKey) {
        boolean exists = repos.notifications.findFirst(n -> userId.equals(n.getUserId()) && dedupeKey.equals(n.getDedupeKey())).isPresent();
        if (exists) return false;
        repos.notifications.save(build(userId, type, title, message, link, dedupeKey));
        return true;
    }

    private Notification build(String userId, NotificationType type, String title, String message, String link, String key) {
        Notification n = new Notification();
        n.setUserId(userId); n.setType(type); n.setTitle(title); n.setMessage(message); n.setLink(link); n.setDedupeKey(key);
        return n;
    }

    public List<JsonObject> listFor(String userId, int limit) {
        return repos.notifications.findWhere(n -> userId.equals(n.getUserId())).stream()
                .sorted(Comparator.comparing(Notification::getCreatedAt).reversed())
                .limit(limit).map(Notification::toApiJson).collect(Collectors.toList());
    }

    public long unreadCount(String userId) {
        return repos.notifications.countWhere(n -> userId.equals(n.getUserId()) && !n.isRead());
    }

    public void markRead(String userId, String id) {
        Notification n = repos.notifications.findById(id).filter(x -> userId.equals(x.getUserId()))
                .orElseThrow(() -> new NotFoundException("Notification"));
        n.setRead(true);
        repos.notifications.save(n);
    }

    public int markAllRead(String userId) {
        List<Notification> list = repos.notifications.findWhere(n -> userId.equals(n.getUserId()) && !n.isRead());
        for (Notification n : list) n.setRead(true);
        repos.notifications.saveAll(list);
        return list.size();
    }

    public void delete(String userId, String id) {
        if (repos.notifications.deleteWhere(n -> n.getId().equals(id) && userId.equals(n.getUserId())) == 0) throw new NotFoundException("Notification");
    }

    public Set<String> adminIds() {
        return repos.users.findWhere(u -> u.getRole() == com.campusmate.model.enums.Role.ADMIN).stream()
                .map(u -> u.getId()).collect(Collectors.toSet());
    }
}
