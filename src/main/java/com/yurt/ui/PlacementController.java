package com.yurt.ui;

import com.yurt.model.Placement;
import com.yurt.model.Room;
import com.yurt.model.Student;
import com.yurt.service.PlacementService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/** Yerleştirme görünümünün (placement-view.fxml) denetleyicisi. */
public class PlacementController {

    @FXML private ListView<Student> studentList;
    @FXML private ListView<Room> roomList;
    @FXML private Label roomListTitle;
    @FXML private Label roomPlaceholder;
    @FXML private Button placeButton;

    @FXML private TableView<Placement> placementTable;
    @FXML private TableColumn<Placement, String> studentNoColumn;
    @FXML private TableColumn<Placement, String> studentNameColumn;
    @FXML private TableColumn<Placement, String> dormitoryColumn;
    @FXML private TableColumn<Placement, String> roomColumn;
    @FXML private TableColumn<Placement, String> startDateColumn;
    @FXML private Button endButton;
    @FXML private Button transferButton;

    private final PlacementService placementService = new PlacementService();

    @FXML
    private void initialize() {
        studentNoColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStudentNo()));
        studentNameColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStudentName()));
        dormitoryColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDormitoryName()));
        roomColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRoomNumber()));
        startDateColumn.setCellValueFactory(c -> new SimpleStringProperty(Formats.date(c.getValue().getStartDate())));

        placeButton.disableProperty().bind(
                studentList.getSelectionModel().selectedItemProperty().isNull()
                        .or(roomList.getSelectionModel().selectedItemProperty().isNull()));
        endButton.disableProperty().bind(placementTable.getSelectionModel().selectedItemProperty().isNull());
        transferButton.disableProperty().bind(placementTable.getSelectionModel().selectedItemProperty().isNull());

        // Öğrenci seçilince ona uygun odaları getir
        studentList.getSelectionModel().selectedItemProperty().addListener((obs, o, student) -> loadRoomsFor(student));

        onRefresh();
    }

    @FXML
    private void onRefresh() {
        UiTasks.run(placementService::getUnplacedStudents, students -> {
            studentList.setItems(FXCollections.observableArrayList(students));
            loadRoomsFor(null);
        });
        UiTasks.run(placementService::getActivePlacements,
                list -> placementTable.setItems(FXCollections.observableArrayList(list)));
    }

    private void loadRoomsFor(Student student) {
        roomList.getItems().clear();
        if (student == null) {
            roomListTitle.setText("Uygun odalar");
            roomPlaceholder.setText("Önce bir öğrenci seçin.");
            return;
        }
        roomListTitle.setText("Uygun odalar (" + student.getFullName() + ", "
                + student.getGender().getDisplayName().toLowerCase(java.util.Locale.forLanguageTag("tr")) + ")");
        roomPlaceholder.setText("Bu öğrenci için uygun boş oda yok.");
        UiTasks.run(() -> placementService.getSuitableRoomsFor(student), rooms -> {
            // Yanıt gelene kadar seçim değiştiyse eski sonucu gösterme
            if (student.equals(studentList.getSelectionModel().getSelectedItem())) {
                roomList.setItems(FXCollections.observableArrayList(rooms));
            }
        });
    }

    @FXML
    private void onPlace() {
        Student student = studentList.getSelectionModel().getSelectedItem();
        Room room = roomList.getSelectionModel().getSelectedItem();
        if (student == null || room == null) {
            return;
        }
        UiTasks.run(() -> placementService.placeStudent(student, room.getId()), placement -> {
            Dialogs.info(student.getFullName() + ", " + placement.getRoomLabel() + " odasına yerleştirildi.");
            onRefresh();
        });
    }

    /** Seçili yerleşimdeki öğrenciyi başka bir uygun odaya taşır. */
    @FXML
    private void onTransfer() {
        Placement p = placementTable.getSelectionModel().getSelectedItem();
        if (p == null) return;
        UiTasks.run(() -> placementService.getTransferTargets(p), rooms -> {
            if (rooms.isEmpty()) {
                Dialogs.info(p.getStudentName() + " için taşınabilecek uygun (müsait, boş yatağı olan, cinsiyeti uyumlu) oda yok.");
                return;
            }
            FormDialog form = new FormDialog(placementTable, "Başka Odaya Taşı - " + p.getStudentName());
            Label currentRoom = form.add("Mevcut oda:", new Label(p.getRoomLabel()));
            currentRoom.getStyleClass().add("field-label");
            ComboBox<Room> target = form.add("Yeni oda:", new ComboBox<>(FXCollections.observableArrayList(rooms)));
            target.setPromptText("Oda seçin");
            form.addNote("Mevcut yerleşim bugün itibarıyla sonlandırılır ve yeni odada yeni yerleşim başlar. Öğrenciye bildirim gönderilir.");
            boolean saved = form.showAndSave(() -> {
                if (target.getValue() == null) {
                    throw new com.yurt.service.BusinessRuleException("Yeni oda seçilmelidir.");
                }
                placementService.transferStudent(p.getId(), target.getValue().getId());
            });
            if (saved) onRefresh();
        });
    }

    @FXML
    private void onEndPlacement() {
        Placement p = placementTable.getSelectionModel().getSelectedItem();
        if (p == null) {
            return;
        }
        if (!Dialogs.confirm(p.getStudentName() + " öğrencisinin " + p.getRoomLabel()
                + " odasındaki yerleşimi bugün itibarıyla sonlandırılsın mı?")) {
            return;
        }
        UiTasks.runVoid(() -> placementService.endPlacement(p.getId()), this::onRefresh);
    }
}
