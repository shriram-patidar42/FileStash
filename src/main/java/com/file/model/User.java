package com.file.model;

import jakarta.persistence.*;
import java.util.Set;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = true, length = 500)
    private String about;

    // --- NEW: For Storage Quota ---
    @Column(nullable = false, columnDefinition = "BIGINT DEFAULT 0")
    private long totalStorageUsed;


    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getAbout() { return about; }
    public void setAbout(String about) { this.about = about; }

    // --- NEW GETTER/SETTER ---
    public long getTotalStorageUsed() { return totalStorageUsed; }
    public void setTotalStorageUsed(long totalStorageUsed) { this.totalStorageUsed = totalStorageUsed; }
}