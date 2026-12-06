package com.yurt.factory;

import com.yurt.model.Role;
import com.yurt.model.Staff;
import com.yurt.model.Student;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Factory deseni: role göre doğru kullanıcı türü üretilir. */
@DisplayName("UserFactory (Factory deseni)")
class UserFactoryTest {

    @Test
    @DisplayName("Role göre Student / Staff üretir")
    void createByRole() {
        assertInstanceOf(Student.class, UserFactory.create(Role.STUDENT));
        assertInstanceOf(Staff.class, UserFactory.create(Role.STAFF));
    }

    @Test
    @DisplayName("Veritabanı rol kodunu büyük/küçük harf ve boşluktan bağımsız okur")
    void createByCode() {
        assertInstanceOf(Student.class, UserFactory.create("STUDENT"));
        assertInstanceOf(Staff.class, UserFactory.create(" staff "));
    }

    @Test
    @DisplayName("Boş veya bilinmeyen rol reddedilir")
    void invalidRole() {
        assertThrows(IllegalArgumentException.class, () -> UserFactory.create((Role) null));
        assertThrows(IllegalArgumentException.class, () -> UserFactory.create(" "));
        assertThrows(IllegalArgumentException.class, () -> UserFactory.create("ADMIN"));
    }
}
