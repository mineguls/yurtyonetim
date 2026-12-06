package com.yurt.model;

/** Yurt personeli. users + staff tablolarına karşılık gelir. */
public class Staff extends User {

    private String employeeNo;
    private String title;
    /** Sorumlu olduğu bina; atanmamışsa null. */
    private Integer dormitoryId;

    @Override
    public Role getRole() {
        return Role.STAFF;
    }

    public String getEmployeeNo() { return employeeNo; }
    public void setEmployeeNo(String employeeNo) { this.employeeNo = employeeNo; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public Integer getDormitoryId() { return dormitoryId; }
    public void setDormitoryId(Integer dormitoryId) { this.dormitoryId = dormitoryId; }
}
