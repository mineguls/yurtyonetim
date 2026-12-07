package com.yurt.ui;

import com.yurt.model.Dormitory;
import com.yurt.model.Room;
import com.yurt.model.RoomStatus;
import com.yurt.service.DormitoryService;
import com.yurt.service.RoomService;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Odalar görünümünün (rooms-view.fxml) denetleyicisi. */
public class RoomsController {

    private static final Locale TR = Locale.forLanguageTag("tr");

    @FXML private TextField searchField;
    @FXML private ComboBox<Dormitory> dormitoryFilter;
    @FXML private TableView<Room> roomTable;
    @FXML private TableColumn<Room, String> dormitoryColumn;
    @FXML private TableColumn<Room, String> roomNumberColumn;
    @FXML private TableColumn<Room, Integer> floorColumn;
    @FXML private TableColumn<Room, Integer> capacityColumn;
    @FXML private TableColumn<Room, String> occupancyColumn;
    @FXML private TableColumn<Room, String> statusColumn;
    @FXML private TableColumn<Room, String> featuresColumn;
    @FXML private Label summaryLabel;
    @FXML private ComboBox<RoomStatus> statusCombo;
    @FXML private Button changeStatusButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;

    private final RoomService roomService = new RoomService();
    private final DormitoryService dormitoryService = new DormitoryService();
    private final FilteredList<Room> filtered = new FilteredList<>(FXCollections.observableArrayList());

    /** Filtrede "Tüm binalar" seçeneği için id'si olmayan yer tutucu. */
    private final Dormitory allDormitories = createAllOption();

    @FXML
    private void initialize() {
        dormitoryColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDormitoryName()));
        roomNumberColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRoomNumber()));
        floorColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getFloor()));
        capacityColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getCapacity()));
        occupancyColumn.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getOccupancy() + " / " + c.getValue().getCapacity()));
        statusColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().getDisplayName()));
        featuresColumn.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getFeatures() == null ? "-" : c.getValue().getFeatures()));
        roomTable.setItems(filtered);
        searchField.textProperty().addListener((obs, o, n) -> applyFilter());

        // Satır renklendirme: dolu odalar kırmızımsı, kullanım dışı odalar gri; çift tıklama: düzenle
        roomTable.setRowFactory(tv -> {
            TableRow<Room> row = new TableRow<>() {
                @Override
                protected void updateItem(Room room, boolean empty) {
                    super.updateItem(room, empty);
                    getStyleClass().removeAll("row-full", "row-inactive");
                    if (!empty && room != null) {
                        if (room.getStatus() != RoomStatus.AVAILABLE) getStyleClass().add("row-inactive");
                        else if (room.isFull()) getStyleClass().add("row-full");
                    }
                }
            };
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) onEdit();
            });
            return row;
        });
        editButton.disableProperty().bind(roomTable.getSelectionModel().selectedItemProperty().isNull());
        deleteButton.disableProperty().bind(roomTable.getSelectionModel().selectedItemProperty().isNull());

        statusCombo.setItems(FXCollections.observableArrayList(RoomStatus.values()));
        changeStatusButton.disableProperty().bind(
                roomTable.getSelectionModel().selectedItemProperty().isNull()
                        .or(statusCombo.valueProperty().isNull()));
        roomTable.getSelectionModel().selectedItemProperty().addListener((obs, o, room) -> {
            if (room != null) statusCombo.setValue(room.getStatus());
        });

        // Bina filtresi değişince odaları yeniden yükle
        dormitoryFilter.valueProperty().addListener((obs, o, n) -> onRefresh());

        loadDormitories();
    }

    private void loadDormitories() {
        UiTasks.run(dormitoryService::getAll, list -> {
            List<Dormitory> items = new ArrayList<>();
            items.add(allDormitories);
            items.addAll(list);
            dormitoryFilter.setItems(FXCollections.observableArrayList(items));
            dormitoryFilter.setValue(allDormitories); // Listener odaları yükler
        });
    }

    @FXML
    private void onRefresh() {
        Dormitory selected = dormitoryFilter.getValue();
        Integer dormitoryId = selected == null ? null : selected.getId();
        Integer selectedRoomId = roomTable.getSelectionModel().getSelectedItem() != null
                ? roomTable.getSelectionModel().getSelectedItem().getId() : null;

        UiTasks.run(() -> roomService.getRooms(dormitoryId), rooms -> {
            ((javafx.collections.ObservableList<Room>) filtered.getSource()).setAll(rooms);
            applyFilter();
            // Yenilemeden sonra önceki seçimi koru
            if (selectedRoomId != null) {
                rooms.stream().filter(r -> r.getId().equals(selectedRoomId)).findFirst()
                        .ifPresent(r -> roomTable.getSelectionModel().select(r));
            }
        });
    }

    /** Oda no, bina adı veya özelliklere göre metin araması (bina filtresiyle birlikte çalışır). */
    private void applyFilter() {
        String q = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(TR);
        filtered.setPredicate(r -> q.isEmpty()
                || (r.getRoomNumber() + " " + r.getDormitoryName() + " " + (r.getFeatures() == null ? "" : r.getFeatures()))
                        .toLowerCase(TR).contains(q));
        updateSummary(List.copyOf(filtered));
    }

    @FXML
    private void onChangeStatus() {
        Room room = roomTable.getSelectionModel().getSelectedItem();
        RoomStatus newStatus = statusCombo.getValue();
        if (room == null || newStatus == null || room.getStatus() == newStatus) {
            return;
        }
        if (!Dialogs.confirm(room.getLabel() + " odasının durumu '" + newStatus.getDisplayName()
                + "' olarak değiştirilsin mi?")) {
            return;
        }
        UiTasks.runVoid(() -> roomService.changeStatus(room.getId(), newStatus), this::onRefresh);
    }

    @FXML
    private void onAdd() {
        if (showForm(null)) onRefresh();
    }

    @FXML
    private void onEdit() {
        Room selected = roomTable.getSelectionModel().getSelectedItem();
        if (selected != null && showForm(selected)) onRefresh();
    }

    @FXML
    private void onDelete() {
        Room r = roomTable.getSelectionModel().getSelectedItem();
        if (r == null || !Dialogs.confirm(r.getLabel() + " odası silinsin mi?")) return;
        UiTasks.runVoid(() -> roomService.delete(r.getId()), this::onRefresh);
    }

    /** Ekleme (existing == null) veya düzenleme formu. Kayıt yapıldıysa true döner. */
    private boolean showForm(Room existing) {
        boolean isNew = existing == null;
        List<Dormitory> dorms = dormitoryFilter.getItems().stream().filter(d -> d.getId() != null).toList();
        if (dorms.isEmpty()) {
            Dialogs.error("Önce 'Binalar' ekranından bir bina ekleyin.");
            return false;
        }
        FormDialog form = new FormDialog(roomTable, isNew ? "Yeni Oda" : "Odayı Düzenle");

        ComboBox<Dormitory> dorm = form.add("Bina:", new ComboBox<>(FXCollections.observableArrayList(dorms)));
        if (isNew) {
            Dormitory filter = dormitoryFilter.getValue();
            dorm.setValue(filter != null && filter.getId() != null ? filter : dorms.getFirst());
        } else {
            dorm.setValue(dorms.stream().filter(d -> d.getId() == existing.getDormitoryId()).findFirst().orElse(null));
        }
        TextField number = form.add("Oda numarası:", new TextField(isNew ? "" : existing.getRoomNumber()));
        Spinner<Integer> floor = form.add("Kat:", FormDialog.intSpinner(0, DormitoryService.MAX_FLOORS,
                isNew ? 1 : existing.getFloor()));
        Spinner<Integer> capacity = form.add("Kapasite:", FormDialog.intSpinner(RoomService.MIN_CAPACITY,
                RoomService.MAX_CAPACITY, isNew ? 2 : existing.getCapacity()));
        TextField features = form.add("Özellikler:", new TextField(isNew || existing.getFeatures() == null ? "" : existing.getFeatures()));
        features.setPromptText("isteğe bağlı, örn. Balkonlu, Banyolu, Çalışma masası");

        Label floorInfo = new Label();
        floorInfo.getStyleClass().add("muted");
        form.add("", floorInfo);
        Runnable updateInfo = () -> floorInfo.setText(dorm.getValue() == null ? ""
                : dorm.getValue().getName() + " " + dorm.getValue().getFloorCount() + " katlı (0 = zemin kat).");
        dorm.valueProperty().addListener((obs, o, n) -> updateInfo.run());
        updateInfo.run();
        if (!isNew && existing.getOccupancy() > 0) {
            form.addNote("Odada " + existing.getOccupancy() + " öğrenci kalıyor: kapasite bu sayının altına inemez ve oda başka binaya taşınamaz.");
        }
        if (!isNew) {
            form.addNote("Oda durumu (Müsait/Bakımda/Kapalı) bu formdan değil, ekranın altındaki 'Durumu Değiştir' ile değiştirilir.");
        }

        return form.showAndSave(() -> {
            if (dorm.getValue() == null) {
                throw new com.yurt.service.BusinessRuleException("Bina seçilmelidir.");
            }
            Room r = new Room();
            r.setId(isNew ? null : existing.getId());
            r.setDormitoryId(dorm.getValue().getId());
            r.setRoomNumber(number.getText());
            r.setFloor(FormDialog.value(floor));
            r.setCapacity(FormDialog.value(capacity));
            r.setFeatures(features.getText());
            if (isNew) roomService.create(r);
            else roomService.update(r);
        });
    }

    private void updateSummary(List<Room> rooms) {
        int capacity = rooms.stream().filter(r -> r.getStatus() == RoomStatus.AVAILABLE)
                .mapToInt(Room::getCapacity).sum();
        int occupied = rooms.stream().mapToInt(Room::getOccupancy).sum();
        summaryLabel.setText(rooms.size() + " oda  •  Kullanılabilir kapasite: " + capacity
                + "  •  Dolu yatak: " + occupied);
    }

    private static Dormitory createAllOption() {
        Dormitory all = new Dormitory();
        all.setName("Tüm binalar");
        return all;
    }
}
