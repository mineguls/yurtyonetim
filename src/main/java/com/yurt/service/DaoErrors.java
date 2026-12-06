package com.yurt.service;

import com.yurt.dao.DaoException;

import java.util.Map;

/**
 * Veritabanı kısıt ihlallerini (UNIQUE, FOREIGN KEY) kullanıcıya gösterilecek Türkçe mesajlara çevirir.
 * MySQL hata mesajı ihlal edilen kısıtın adını içerdiği için kısıt adı → mesaj eşlemesi kullanılır.
 */
final class DaoErrors {

    private DaoErrors() {
    }

    /**
     * Hata mesajında eşlemedeki kısıt adlarından biri geçiyorsa karşılık gelen {@link BusinessRuleException}'ı,
     * geçmiyorsa orijinal hatayı döndürür (çağıran taraf {@code throw} eder).
     */
    static RuntimeException translate(DaoException e, Map<String, String> constraintMessages) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        for (Map.Entry<String, String> entry : constraintMessages.entrySet()) {
            if (msg.contains(entry.getKey())) {
                return new BusinessRuleException(entry.getValue());
            }
        }
        return e;
    }
}
