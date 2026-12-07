package com.yurt.security.lookup;

import com.yurt.model.User;

import java.util.Optional;

/**
 * Strategy deseni: girişte yazılan tanımlayıcıdan (kullanıcı adı, e-posta, öğrenci no) kullanıcıyı
 * bulma algoritmalarının ortak arayüzü.
 * <p>
 * {@code AuthService} hangi tanımlayıcı türünün yazıldığını bilmez; kayıtlı stratejilerden
 * tanımlayıcıyı destekleyenleri sırayla dener. Yeni bir giriş yöntemi (ör. TC kimlik no)
 * eklemek için yeni bir strateji yazmak yeterlidir; {@code AuthService} değişmez.
 */
public interface UserLookupStrategy {

    /** Kullanıcıya gösterilebilecek kısa ad (ör. "E-posta"). */
    String name();

    /** Bu strateji verilen tanımlayıcı biçimini işleyebilir mi? (ör. e-posta için '@' içermesi) */
    boolean supports(String identifier);

    /** Tanımlayıcıya karşılık gelen kullanıcıyı arar. */
    Optional<User> find(String identifier);
}
