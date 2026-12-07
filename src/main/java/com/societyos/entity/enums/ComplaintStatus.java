package com.societyos.entity.enums;

import java.util.EnumSet;
import java.util.Set;

public enum ComplaintStatus {
    OPEN,
    ASSIGNED,
    IN_PROGRESS,
    RESOLVED,
    CLOSED,
    ESCALATED;

    public Set<ComplaintStatus> allowedTransitions() {
        return switch (this) {
            case OPEN -> EnumSet.of(ASSIGNED, IN_PROGRESS, ESCALATED);
            case ASSIGNED -> EnumSet.of(IN_PROGRESS, RESOLVED, ESCALATED);
            case IN_PROGRESS -> EnumSet.of(RESOLVED, ESCALATED);
            case ESCALATED -> EnumSet.of(ASSIGNED, IN_PROGRESS, RESOLVED);
            case RESOLVED -> EnumSet.of(CLOSED);
            case CLOSED -> EnumSet.noneOf(ComplaintStatus.class);
        };
    }

    public boolean canTransitionTo(ComplaintStatus target) {
        return target != null && allowedTransitions().contains(target);
    }
}
