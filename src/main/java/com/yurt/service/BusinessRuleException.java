package com.yurt.service;

/** Bir iş kuralı ihlal edildiğinde fırlatılır; mesajı doğrudan kullanıcıya gösterilebilir. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
