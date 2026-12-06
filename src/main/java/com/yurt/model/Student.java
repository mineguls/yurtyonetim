package com.yurt.model;

import java.time.LocalDate;

/** Yurtta kalan öğrenci. users + students tablolarına karşılık gelir. */
public class Student extends User {

    private String studentNo;
    private String department;
    private int classYear;
    private Gender gender;
    private LocalDate birthDate;

    @Override
    public Role getRole() {
        return Role.STUDENT;
    }

    public String getStudentNo() { return studentNo; }
    public void setStudentNo(String studentNo) { this.studentNo = studentNo; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public int getClassYear() { return classYear; }
    public void setClassYear(int classYear) { this.classYear = classYear; }

    public Gender getGender() { return gender; }
    public void setGender(Gender gender) { this.gender = gender; }

    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }

    /** Listelerde "2023001 - Zeynep Kaya" biçiminde görünür. */
    @Override
    public String toString() {
        return studentNo + " - " + getFullName();
    }
}
