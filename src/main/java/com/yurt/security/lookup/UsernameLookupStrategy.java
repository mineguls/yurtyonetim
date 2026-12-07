package com.yurt.security.lookup;

import com.yurt.dao.UserDao;
import com.yurt.model.User;

import java.util.Optional;

/** Kullanıcı adıyla arama; her tanımlayıcıyı dener (son çare stratejisi). */
public class UsernameLookupStrategy implements UserLookupStrategy {

    private final UserDao userDao;

    public UsernameLookupStrategy(UserDao userDao) {
        this.userDao = userDao;
    }

    @Override
    public String name() {
        return "Kullanıcı adı";
    }

    @Override
    public boolean supports(String identifier) {
        return true;
    }

    @Override
    public Optional<User> find(String identifier) {
        return userDao.findByUsername(identifier);
    }
}
