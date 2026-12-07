package com.yurt.factory;

import com.yurt.model.Role;
import com.yurt.model.Student;
import com.yurt.model.User;

/** Somut yaratıcı (Concrete Creator): öğrenci nesnesi üretir. */
public class StudentFactory extends UserFactory {

    @Override
    protected User createUser() {
        return new Student();
    }

    @Override
    public Role getRole() {
        return Role.STUDENT;
    }
}
