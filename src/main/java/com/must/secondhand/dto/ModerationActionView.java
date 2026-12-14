package com.must.secondhand.dto;

import com.must.secondhand.model.entity.ModerationAction;

import java.time.Instant;

/** One row of the admin audit trail. */
public record ModerationActionView(
        Long id,
        Long actorId,
        String actorName,
        String action,
        String targetType,
        Long targetId,
        String reason,
        String detail,
        Instant createdAt
) {

    public static ModerationActionView of(ModerationAction action) {
        return new ModerationActionView(action.getId(), action.getActorId(), action.getActorName(),
                action.getAction(), action.getTargetType(), action.getTargetId(), action.getReason(),
                action.getDetail(), action.getCreatedAt());
    }
}
