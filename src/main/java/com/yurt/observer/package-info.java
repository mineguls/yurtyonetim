/**
 * Observer (Gözlemci) deseni.
 * <p>
 * {@link com.yurt.observer.LeaveRequestSubject} (izin talebi servisi) bir olay olduğunda
 * kayıtlı tüm {@link com.yurt.observer.LeaveRequestObserver} nesnelerini haberdar eder.
 * Servis, gözlemcilerin ne yaptığını bilmez; yeni bir tepki (ör. e-posta) eklemek için
 * yalnızca yeni bir gözlemci yazıp kaydetmek yeterlidir.
 */
package com.yurt.observer;
