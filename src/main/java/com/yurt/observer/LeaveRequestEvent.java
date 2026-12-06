package com.yurt.observer;

import com.yurt.model.LeaveRequest;

/**
 * İzin talebiyle ilgili olay.
 *
 * @param type    olayın türü
 * @param request olayın ilgili olduğu talep (güncel hali)
 */
public record LeaveRequestEvent(Type type, LeaveRequest request) {

    public enum Type {
        CREATED, APPROVED, REJECTED, CANCELLED
    }
}
