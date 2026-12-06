package com.yurt.model.state;

/** Mevcut durumda izin verilmeyen bir işlem istendiğinde fırlatılır; mesajı kullanıcıya gösterilebilir. */
public class InvalidStateTransitionException extends RuntimeException {

    public InvalidStateTransitionException(String message) {
        super(message);
    }
}
