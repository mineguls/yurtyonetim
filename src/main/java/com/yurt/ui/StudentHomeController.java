package com.yurt.ui;

import com.yurt.model.Student;
import com.yurt.model.User;
import com.yurt.security.Session;
import javafx.fxml.FXML;
import javafx.scene.control.ToggleButton;

/** Öğrenci ana ekranının (student-home.fxml) denetleyicisi. */
public class StudentHomeController extends HomeController {

    @FXML private ToggleButton roomButton;
    @FXML private ToggleButton leaveButton;

    @FXML
    private void initialize() {
        User user = Session.getInstance().requireUser();
        String info = user instanceof Student s
                ? "Öğrenci No: " + s.getStudentNo() + "  •  " + s.getDepartment() + "  •  " + s.getClassYear() + ". sınıf"
                : "";
        initCommon("Hoş geldin, " + user.getFullName(), info);
        select(roomButton, "student-room-view.fxml");
    }

    @FXML
    private void onShowRoom() {
        showView("student-room-view.fxml");
    }

    @FXML
    private void onShowLeave() {
        showView("student-leave-view.fxml");
    }
}
