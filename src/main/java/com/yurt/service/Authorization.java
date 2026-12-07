package com.yurt.service;

import com.yurt.model.Staff;
import com.yurt.model.Student;
import com.yurt.model.User;
import com.yurt.security.Session;

/** Servislerde ortak kullanılan rol (yetki) kontrolleri. */
final class Authorization {

    private Authorization() {
    }

    /** Oturumdaki kullanıcı personel değilse işlemi reddeder. */
    static Staff requireStaff() {
        User user = Session.getInstance().requireUser();
        if (!(user instanceof Staff s)) {
            throw new BusinessRuleException("Bu işlem yalnızca personel tarafından yapılabilir.");
        }
        return s;
    }

    /** Oturumdaki kullanıcı personel ya da verilen kullanıcının kendisi değilse işlemi reddeder. */
    static User requireStaffOrSelf(int userId) {
        User user = Session.getInstance().requireUser();
        if (!(user instanceof Staff) && user.getId() != userId) {
            throw new BusinessRuleException("Bu bilgiye yalnızca personel veya kaydın sahibi erişebilir.");
        }
        return user;
    }

    /** Oturumdaki kullanıcı öğrenci değilse işlemi reddeder. */
    static Student requireStudent() {
        User user = Session.getInstance().requireUser();
        if (!(user instanceof Student s)) {
            throw new BusinessRuleException("Bu işlem yalnızca öğrenciler tarafından yapılabilir.");
        }
        return s;
    }
}
