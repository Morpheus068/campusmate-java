package com.campusmate.service;

import com.campusmate.json.JsonObject;
import com.campusmate.model.AuditLog;
import com.campusmate.model.User;
import com.campusmate.repository.Repositories;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** Writes and reads the audit trail (who did what, when). */
public class AuditService {
    private final Repositories repos;

    public AuditService(Repositories repos) { this.repos = repos; }

    public void log(User actor, String action, String entityType, String entityId, String details) {
        AuditLog log = new AuditLog();
        log.setActorId(actor == null ? "system" : actor.getId());
        log.setActorName(actor == null ? "System" : actor.getFullName());
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setDetails(details);
        repos.auditLogs.save(log);
    }

    public List<JsonObject> recent(int limit, String query) {
        String q = query == null ? "" : query.toLowerCase();
        return repos.auditLogs.findAll().stream()
                .filter(l -> q.isEmpty() || (l.getAction() + " " + l.getActorName() + " " + l.getEntityType() + " "
                        + l.getDetails()).toLowerCase().contains(q))
                .sorted(Comparator.comparing(AuditLog::getCreatedAt).reversed())
                .limit(limit)
                .map(AuditLog::toApiJson)
                .collect(Collectors.toList());
    }
}
