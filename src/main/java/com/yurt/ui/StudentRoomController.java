package com.yurt.ui;

import com.yurt.security.Session;
import com.yurt.service.PlacementService;
import javafx.fxml.FXML;
import javafx.scene.control.Label;

/** Öğrencinin "Odam" görünümü (student-room-view.fxml). */
public class StudentRoomController {

    @FXML private Label roomLabel;
    @FXML private Label roomDetailLabel;

    private final PlacementService placementService = new PlacementService();

    @FXML
    private void initialize() {
        int studentId = Session.getInstance().requireUser().getId();
        UiTasks.run(() -> placementService.getActivePlacementOf(studentId), placement -> {
            if (placement.isPresent()) {
                roomLabel.setText(placement.get().getRoomLabel());
                roomDetailLabel.setText("Yerleşim tarihi: " + Formats.date(placement.get().getStartDate()));
            } else {
                roomLabel.setText("Henüz bir odaya yerleştirilmediniz.");
                roomDetailLabel.setText("Yerleştirme işlemi yurt personeli tarafından yapılır.");
            }
        });
    }
}
