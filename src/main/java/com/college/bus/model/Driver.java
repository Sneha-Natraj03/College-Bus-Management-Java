package com.college.bus.model;

/** INHERITANCE: Driver also extends BaseUser but has driver-specific registration data. */
public class Driver extends BaseUser {
    private String registrationNo;
    public Driver(String name, String email, String registrationNo) {
        super(name, email, "driver");
        this.registrationNo = registrationNo;
    }
    public String getRegistrationNo() { return registrationNo; }
    public void setRegistrationNo(String registrationNo) { this.registrationNo = registrationNo; }
    @Override public String getAccountTypeDescription() { return "Driver account"; }
}
