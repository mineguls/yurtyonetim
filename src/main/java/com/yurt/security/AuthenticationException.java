package com.yurt.security;

/** Giriş başarısız olduğunda fırlatılır; mesajı doğrudan kullanıcıya gösterilebilir. */
public class AuthenticationException extends Exception {

    public AuthenticationException(String message) {
        super(message);
    }
}
