package com.yurt.security.lookup;

import com.yurt.dao.UserDao;
import com.yurt.model.User;

import java.util.Optional;

/** Öğrenci numarasıyla arama; yalnızca rakamlardan oluşan tanımlayıcılar için çalışır. */
public class StudentNoLookupStrategy implements UserLookupStrategy {

    private final UserDao userDao;

    public StudentNoLookupStrategy(UserDao userDao) {
        this.userDao = userDao;
    }

    @Override
    public String name() {
        return "Öğrenci no";
    }

    @Override
    public boolean supports(String identifier) {
        return identifier.chars().allMatch(Character::isDigit);
    }

    @Override
    public Optional<User> find(String identifier) {
        return userDao.findByStudentNo(identifier);
    }
}
