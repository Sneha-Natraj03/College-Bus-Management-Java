package com.college.bus.model;

/** INHERITANCE: Student extends BaseUser and reuses its common user fields. */
public class Student extends BaseUser {
    private String usn;
    private String boardingPoint;

    // Creates a Student object and initializes both inherited and student-specific data.
    public Student(String name, String email, String usn, String boardingPoint) {
        super(name, email, "student");
        this.usn = usn;
        this.boardingPoint = boardingPoint;
    }
    public String getUsn() { return usn; }
    public void setUsn(String usn) { this.usn = usn; }
    public String getBoardingPoint() { return boardingPoint; }
    public void setBoardingPoint(String boardingPoint) { this.boardingPoint = boardingPoint; }
    @Override public String getAccountTypeDescription() { return "Student account"; }
}
