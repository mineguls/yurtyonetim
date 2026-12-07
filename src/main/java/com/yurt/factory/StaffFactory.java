package com.yurt.factory;

import com.yurt.model.Role;
import com.yurt.model.Staff;
import com.yurt.model.User;

/** Somut yaratıcı (Concrete Creator): personel nesnesi üretir. */
public class StaffFactory extends UserFactory {

    @Override
    protected User createUser() {
        return new Staff();
    }

    @Override
    public Role getRole() {
        return Role.STAFF;
    }
}
