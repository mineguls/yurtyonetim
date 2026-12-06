package com.yurt.ui;

import com.yurt.model.Dormitory;
import com.yurt.model.DormitoryGender;
import com.yurt.service.DormitoryService;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

/** Binalar görünümü (dormitories-view.fxml): listeleme, ekleme, düzenleme, silme. */
public class DormitoriesController {

    @FXML private TableView<Dormitory> dormitoryTable;
    @FXML private TableColumn<Dormitory, String> nameColumn;
    @FXML private TableColumn<Dormitory, String> genderColumn;
    @FXML private TableColumn<Dormitory, String> addressColumn;
    @FXML private TableColumn<Dormitory, Integer> floorColumn;
    @FXML private TableColumn<Dormitory, Integer> roomCountColumn;
    @FXML private TableColumn<Dormitory, Integer> capacityColumn;
    @FXML private TableColumn<Dormitory, String> occupancyColumn;
    @FXML private Button editButton;
    @FXML private Button deleteButton;

    private final DormitoryService dormitoryService = new DormitoryService();

    @FXML
    private void initialize() {
        nameColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        genderColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getGender().getDisplayName()));
        addressColumn.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getAddress() == null ? "" : c.getValue().getAddress()));
        floorColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getFloorCount()));
        roomCountColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getRoomCount()));
        capacityColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getTotalCapacity()));
        occupancyColumn.setCellValueFactory(c -> {
            Dormitory d = c.getValue();
            String percent = d.getTotalCapacity() == 0 ? "-" : "%" + Math.round(100.0 * d.getOccupancy() / d.getTotalCapacity());
            return new SimpleStringProperty(d.getOccupancy() + " öğrenci (" + percent + ")");
        });

        editButton.disableProperty().bind(dormitoryTable.getSelectionModel().selectedItemProperty().isNull());
        deleteButton.disableProperty().bind(dormitoryTable.getSelectionModel().selectedItemProperty().isNull());

        // Çift tıklayınca düzenle
        dormitoryTable.setRowFactory(tv -> {
            TableRow<Dormitory> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) onEdit();
            });
            return row;
        });

        onRefresh();
    }

    @FXML
    private void onRefresh() {
        UiTasks.run(dormitoryService::getAll,
                list -> dormitoryTable.setItems(FXCollections.observableArrayList(list)));
    }

    @FXML
    private void onAdd() {
        if (showForm(null)) onRefresh();
    }

    @FXML
    private void onEdit() {
        Dormitory selected = dormitoryTable.getSelectionModel().getSelectedItem();
        if (selected != null && showForm(selected)) onRefresh();
    }

    @FXML
    private void onDelete() {
        Dormitory d = dormitoryTable.getSelectionModel().getSelectedItem();
        if (d == null || !Dialogs.confirm(d.getName() + " binası silinsin mi?")) return;
        UiTasks.runVoid(() -> dormitoryService.delete(d.getId()), this::onRefresh);
    }

    /** Ekleme (existing == null) veya düzenleme formu. Kayıt yapıldıysa true döner. */
    private boolean showForm(Dormitory existing) {
        boolean isNew = existing == null;
        FormDialog form = new FormDialog(dormitoryTable, isNew ? "Yeni Bina" : "Binayı Düzenle");

        TextField name = form.add("Bina adı:", new TextField(isNew ? "" : existing.getName()));
        ComboBox<DormitoryGender> gender = form.add("Tür:", new ComboBox<>(
                FXCollections.observableArrayList(DormitoryGender.values())));
        gender.setButtonCell(genderCell());
        gender.setCellFactory(lv -> genderCell());
        gender.setValue(isNew ? DormitoryGender.FEMALE : existing.getGender());
        TextField address = form.add("Adres:", new TextField(isNew || existing.getAddress() == null ? "" : existing.getAddress()));
        Spinner<Integer> floors = form.add("Kat sayısı:", FormDialog.intSpinner(1, DormitoryService.MAX_FLOORS,
                isNew ? 3 : existing.getFloorCount()));
        if (!isNew && existing.getOccupancy() > 0) {
            form.addNote("Binada " + existing.getOccupancy() + " öğrenci kalıyor; tür yalnızca bu öğrencilerle uyumlu bir türe değiştirilebilir.");
        }

        return form.showAndSave(() -> {
            Dormitory d = new Dormitory();
            d.setId(isNew ? null : existing.getId());
            d.setName(name.getText());
            d.setGender(gender.getValue());
            d.setAddress(address.getText());
            d.setFloorCount(FormDialog.value(floors));
            if (isNew) dormitoryService.create(d);
            else dormitoryService.update(d);
        });
    }

    private static ListCell<DormitoryGender> genderCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(DormitoryGender g, boolean empty) {
                super.updateItem(g, empty);
                setText(empty || g == null ? null : g.getDisplayName());
            }
        };
    }
}
