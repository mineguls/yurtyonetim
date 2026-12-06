package com.yurt.observer;

/** İzin talebi olaylarını dinleyen gözlemci. */
@FunctionalInterface
public interface LeaveRequestObserver {

    void onLeaveRequestEvent(LeaveRequestEvent event);
}
