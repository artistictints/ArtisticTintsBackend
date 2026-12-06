package com.example.ecommerce.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "customer_feedback")
public class Feedback {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_name", nullable = false, length = 100)
    private String customerName;

    @Column(nullable = false, length = 160)
    private String email;

    @Column(nullable = false, length = 2000)
    private String message;

    @Column(nullable = false, length = 160)
    private String recipient = "artistictints2@gmail.com";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected Feedback() {
        // Required by JPA.
    }

    public Feedback(String customerName, String email, String message) {
        this.customerName = customerName;
        this.email = email;
        this.message = message;
        this.recipient = "artistictints2@gmail.com";
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getCustomerName() { return customerName; }
    public String getEmail() { return email; }
    public String getMessage() { return message; }
    public String getRecipient() { return recipient; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
