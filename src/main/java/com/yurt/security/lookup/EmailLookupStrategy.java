package com.yurt.security.lookup;

import com.yurt.dao.UserDao;
import com.yurt.model.User;

import java.util.Optional;

/** E-posta adresiyle arama; yalnızca '@' içeren tanımlayıcılar için çalışır. */
public class EmailLookupStrategy implements UserLookupStrategy {

    private final UserDao userDao;

    public EmailLookupStrategy(UserDao userDao) {
        this.userDao = userDao;
    }

    @Override
    public String name() {
        return "E-posta";
    }

    @Override
    public boolean supports(String identifier) {
        return identifier.contains("@");
    }

    @Override
    public Optional<User> find(String identifier) {
        return userDao.findByEmail(identifier);
    }
}
