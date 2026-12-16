package com.college.bus.model;

/**
 * ABSTRACTION: Common user details are represented by an abstract parent class.
 * ENCAPSULATION: fields are private and accessed through getters/setters.
 */
public abstract class BaseUser {
    private String name;
    private String email;
    private String role;

    // Constructor initializes the common state of every user object.
    protected BaseUser(String name, String email, String role) {
        this.name = name;
        this.email = email;
        this.role = role;
    }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    // POLYMORPHISM: subclasses provide their own description implementation.
    public abstract String getAccountTypeDescription();
}
