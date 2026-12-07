package com.yurt.ui;

import com.yurt.model.Room;
import com.yurt.service.PlacementService;
import com.yurt.service.PlacementService.MyRoom;
import com.yurt.service.PlacementService.Roommate;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

/** Öğrencinin "Odam" görünümü (student-room-view.fxml): oda bilgileri ve oda arkadaşları. */
public class StudentRoomController {

    @FXML private Label roomLabel;
    @FXML private Label roomDetailLabel;
    @FXML private VBox roommatesBox;
    @FXML private TableView<Roommate> roommateTable;
    @FXML private TableColumn<Roommate, String> nameColumn;
    @FXML private TableColumn<Roommate, String> departmentColumn;
    @FXML private TableColumn<Roommate, Integer> classColumn;

    private final PlacementService placementService = new PlacementService();

    @FXML
    private void initialize() {
        nameColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().fullName()));
        departmentColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().department()));
        classColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().classYear()));
        roommateTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        UiTasks.run(placementService::getMyRoom, myRoom -> {
            if (myRoom.isPresent()) {
                show(myRoom.get());
            } else {
                roomLabel.setText("Henüz bir odaya yerleştirilmediniz.");
                roomDetailLabel.setText("Yerleştirme işlemi yurt personeli tarafından yapılır.");
                roommatesBox.setVisible(false);
                roommatesBox.setManaged(false);
            }
        });
    }

    private void show(MyRoom myRoom) {
        Room room = myRoom.room();
        roomLabel.setText(room.getDormitoryName() + "  •  Oda " + room.getRoomNumber());
        StringBuilder sb = new StringBuilder()
                .append("Kat: ").append(room.getFloor() == 0 ? "Zemin" : room.getFloor())
                .append("\nKapasite: ").append(room.getCapacity()).append(" kişilik")
                .append("  (şu an ").append(room.getOccupancy()).append(" kişi, ")
                .append(room.getFreeBeds()).append(" boş yatak)");
        if (room.getFeatures() != null) {
            sb.append("\nÖzellikler: ").append(room.getFeatures());
        }
        sb.append("\nYerleşim tarihi: ").append(Formats.date(myRoom.placement().getStartDate()));
        roomDetailLabel.setText(sb.toString());
        roommateTable.setItems(FXCollections.observableArrayList(myRoom.roommates()));
    }
}
