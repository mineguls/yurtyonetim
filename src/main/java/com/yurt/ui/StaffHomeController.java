package com.yurt.ui;

import com.yurt.model.Staff;
import com.yurt.model.User;
import com.yurt.security.Session;
import javafx.fxml.FXML;
import javafx.scene.control.ToggleButton;

/** Personel ana ekranının (staff-home.fxml) denetleyicisi. */
public class StaffHomeController extends HomeController {

    @FXML private ToggleButton dashboardButton;

    @FXML
    private void initialize() {
        User user = Session.getInstance().requireUser();
        String info = user instanceof Staff s ? "Sicil No: " + s.getEmployeeNo() + "  •  " + s.getTitle() : "";
        initCommon("Hoş geldiniz, " + user.getFullName(), info);
        select(dashboardButton, "dashboard-view.fxml");
    }

    @FXML
    private void onShowDashboard() {
        showView("dashboard-view.fxml");
    }

    @FXML
    private void onShowDormitories() {
        showView("dormitories-view.fxml");
    }

    @FXML
    private void onShowRooms() {
        showView("rooms-view.fxml");
    }

    @FXML
    private void onShowStudents() {
        showView("students-view.fxml");
    }

    @FXML
    private void onShowPlacement() {
        showView("placement-view.fxml");
    }

    @FXML
    private void onShowLeaveRequests() {
        showView("staff-leave-view.fxml");
    }

    @FXML
    private void onShowStaff() {
        showView("staff-view.fxml");
    }
}
