package com.yurt.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Sistemdeki tüm kullanıcıların ortak soyut sınıfı.
 * Somut alt sınıflar: {@link Student}, {@link Staff}.
 * Nesne oluşturma işi {@code com.yurt.factory.UserFactory} üzerinden yapılır.
 */
public abstract class User {

    private Integer id;
    private String username;
    private String passwordHash;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String address;
    private boolean active = true;
    private LocalDateTime createdAt;

    protected User() {
    }

    /** Her alt sınıf kendi rolünü bildirir. */
    public abstract Role getRole();

    public String getFullName() {
        return firstName + " " + lastName;
    }

    // --- Getter / Setter ---

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    /** İki kullanıcı aynı id'ye sahipse eşittir. */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{id=" + id + ", username='" + username + "'}";
    }
}
