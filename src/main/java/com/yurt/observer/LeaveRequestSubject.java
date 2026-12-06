package com.yurt.observer;

/** Gözlemcilerin kaydolabildiği, izin talebi olaylarını yayınlayan özne. */
public interface LeaveRequestSubject {

    void attach(LeaveRequestObserver observer);

    void detach(LeaveRequestObserver observer);

    void notifyObservers(LeaveRequestEvent event);
}
