package com.yurt.factory;

import com.yurt.model.Role;
import com.yurt.model.Staff;
import com.yurt.model.Student;
import com.yurt.model.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Factory deseni: role göre doğru kullanıcı türü üretilir. */
@DisplayName("UserFactory (Factory Method deseni)")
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

    @Test
    @DisplayName("Factory Method: her rol için kayıtlı somut fabrika kendi türünü üretir")
    void factoryMethodSubclasses() {
        assertInstanceOf(StudentFactory.class, UserFactory.forRole(Role.STUDENT));
        assertInstanceOf(StaffFactory.class, UserFactory.forRole(Role.STAFF));
        for (Role role : Role.values()) {
            User u = UserFactory.forRole(role).newUser();
            assertEquals(role, u.getRole());
            assertTrue(u.isActive());
        }
        assertEquals(Role.values().length, UserFactory.registeredFactories().size());
    }

    @Test
    @DisplayName("Yanlış türde nesne üreten fabrika reddedilir")
    void wrongProductRejected() {
        UserFactory broken = new UserFactory() {
            @Override
            protected User createUser() {
                return new Staff();
            }

            @Override
            public Role getRole() {
                return Role.STUDENT;
            }
        };
        assertThrows(IllegalStateException.class, broken::newUser);
    }
}
