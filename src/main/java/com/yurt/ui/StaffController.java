package com.yurt.ui;

import com.yurt.model.Dormitory;
import com.yurt.model.Staff;
import com.yurt.security.Session;
import com.yurt.service.BusinessRuleException;
import com.yurt.service.DormitoryService;
import com.yurt.service.PasswordPolicy;
import com.yurt.service.StaffService;
import com.yurt.service.StaffService.StaffData;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Personel görünümü (staff-view.fxml): personel hesaplarının eklenmesi, düzenlenmesi, silinmesi. */
public class StaffController {

    /** Ekran için birlikte yüklenen veriler. */
    private record Loaded(List<Dormitory> dormitories, List<Staff> staff) {
    }

    @FXML private TableView<Staff> staffTable;
    @FXML private TableColumn<Staff, String> employeeNoColumn;
    @FXML private TableColumn<Staff, String> nameColumn;
    @FXML private TableColumn<Staff, String> titleColumn;
    @FXML private TableColumn<Staff, String> dormitoryColumn;
    @FXML private TableColumn<Staff, String> emailColumn;
    @FXML private TableColumn<Staff, String> phoneColumn;
    @FXML private TableColumn<Staff, String> statusColumn;
    @FXML private Button editButton;
    @FXML private Button resetPasswordButton;
    @FXML private Button toggleActiveButton;
    @FXML private Button deleteButton;

    private final StaffService staffService = new StaffService();
    private final DormitoryService dormitoryService = new DormitoryService();

    /** "Sorumlu bina yok" seçeneği için id'si olmayan yer tutucu. */
    private final Dormitory noDormitory = createNoDormitory();
    private List<Dormitory> dormitories = List.of();
    private Map<Integer, String> dormitoryNames = Map.of();

    @FXML
    private void initialize() {
        employeeNoColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmployeeNo()));
        nameColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFullName()));
        titleColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTitle()));
        dormitoryColumn.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getDormitoryId() == null ? "-" : dormitoryNames.getOrDefault(c.getValue().getDormitoryId(), "-")));
        emailColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        phoneColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPhone() == null ? "-" : c.getValue().getPhone()));
        statusColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().isActive() ? "Aktif" : "Pasif"));
        staffTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        staffTable.setRowFactory(tv -> {
            TableRow<Staff> row = new TableRow<>() {
                @Override
                protected void updateItem(Staff s, boolean empty) {
                    super.updateItem(s, empty);
                    getStyleClass().remove("row-inactive");
                    if (!empty && s != null && !s.isActive()) getStyleClass().add("row-inactive");
                }
            };
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) onEdit();
            });
            return row;
        });

        var noSelection = staffTable.getSelectionModel().selectedItemProperty().isNull();
        editButton.disableProperty().bind(noSelection);
        resetPasswordButton.disableProperty().bind(noSelection);
        toggleActiveButton.disableProperty().bind(noSelection);
        deleteButton.disableProperty().bind(noSelection);
        staffTable.getSelectionModel().selectedItemProperty().addListener((obs, o, s) -> {
            boolean active = s == null || s.isActive();
            toggleActiveButton.setText(active ? "Pasifleştir" : "Aktifleştir");
        });

        onRefresh();
    }

    @FXML
    private void onRefresh() {
        UiTasks.run(() -> new Loaded(dormitoryService.getAll(), staffService.getAll()), loaded -> {
            dormitories = loaded.dormitories();
            dormitoryNames = loaded.dormitories().stream().collect(Collectors.toMap(Dormitory::getId, Dormitory::getName));
            staffTable.setItems(FXCollections.observableArrayList(loaded.staff()));
        });
    }

    @FXML
    private void onAdd() {
        if (showForm(null)) onRefresh();
    }

    @FXML
    private void onEdit() {
        Staff s = staffTable.getSelectionModel().getSelectedItem();
        if (s != null && showForm(s)) onRefresh();
    }

    @FXML
    private void onResetPassword() {
        Staff s = staffTable.getSelectionModel().getSelectedItem();
        if (s == null) return;
        FormDialog form = new FormDialog(staffTable, "Şifre Sıfırla - " + s.getFullName());
        PasswordField pass = form.add("Yeni şifre:", new PasswordField());
        PasswordField pass2 = form.add("Yeni şifre (tekrar):", new PasswordField());
        form.addNote(PasswordPolicy.description());
        if (form.showAndSave(() -> {
            requireSamePassword(pass, pass2);
            staffService.resetPassword(s.getId(), pass.getText());
        })) {
            Dialogs.info(s.getFullName() + " için yeni şifre kaydedildi.");
        }
    }

    @FXML
    private void onToggleActive() {
        Staff s = staffTable.getSelectionModel().getSelectedItem();
        if (s == null) return;
        boolean activate = !s.isActive();
        if (!Dialogs.confirm(s.getFullName() + " adlı personelin hesabı " + (activate ? "aktifleştirilsin" : "pasifleştirilsin") + " mi?")) {
            return;
        }
        UiTasks.runVoid(() -> staffService.setActive(s.getId(), activate), this::onRefresh);
    }

    @FXML
    private void onDelete() {
        Staff s = staffTable.getSelectionModel().getSelectedItem();
        if (s == null) return;
        if (!Dialogs.confirm(s.getFullName() + " adlı personelin hesabı kalıcı olarak silinsin mi? "
                + "Yaptığı yerleştirme ve izin kararları kayıtlarda kalır.")) {
            return;
        }
        UiTasks.runVoid(() -> staffService.delete(s.getId()), this::onRefresh);
    }

    /** Yeni kayıt (existing == null) veya düzenleme formu. Kayıt yapıldıysa true döner. */
    private boolean showForm(Staff existing) {
        boolean isNew = existing == null;
        FormDialog form = new FormDialog(staffTable, isNew ? "Yeni Personel" : "Personeli Düzenle");
        Function<Function<Staff, String>, String> val = f -> isNew || f.apply(existing) == null ? "" : f.apply(existing);

        TextField employeeNo = form.add("Sicil no:", new TextField(val.apply(Staff::getEmployeeNo)));
        TextField firstName = form.add("Ad:", new TextField(val.apply(Staff::getFirstName)));
        TextField lastName = form.add("Soyad:", new TextField(val.apply(Staff::getLastName)));
        TextField title = form.add("Unvan:", new TextField(val.apply(Staff::getTitle)));
        List<Dormitory> dormOptions = new ArrayList<>();
        dormOptions.add(noDormitory);
        dormOptions.addAll(dormitories);
        ComboBox<Dormitory> dorm = form.add("Sorumlu bina:", new ComboBox<>(FXCollections.observableArrayList(dormOptions)));
        dorm.setValue(isNew || existing.getDormitoryId() == null ? noDormitory
                : dormitories.stream().filter(d -> d.getId().equals(existing.getDormitoryId())).findFirst().orElse(noDormitory));
        TextField email = form.add("E-posta:", new TextField(val.apply(Staff::getEmail)));
        TextField phone = form.add("Telefon:", new TextField(val.apply(Staff::getPhone)));
        phone.setPromptText("isteğe bağlı");
        TextField address = form.add("Adres:", new TextField(val.apply(Staff::getAddress)));
        address.setPromptText("isteğe bağlı");
        TextField username = form.add("Kullanıcı adı:", new TextField(val.apply(Staff::getUsername)));

        PasswordField pass = isNew ? form.add("Başlangıç şifresi:", new PasswordField()) : null;
        PasswordField pass2 = isNew ? form.add("Şifre (tekrar):", new PasswordField()) : null;
        form.addNote(isNew ? PasswordPolicy.description()
                : "Şifre bu formdan değiştirilmez; 'Şifre Sıfırla' butonunu kullanın.");
        if (!isNew && existing.getId().equals(Session.getInstance().requireUser().getId())) {
            form.addNote("Kendi hesabınızı düzenliyorsunuz.");
        }

        return form.showAndSave(() -> {
            Dormitory d = dorm.getValue();
            StaffData data = new StaffData(username.getText(), firstName.getText(), lastName.getText(),
                    email.getText(), phone.getText(), address.getText(), employeeNo.getText(), title.getText(),
                    d == null ? null : d.getId());
            if (isNew) {
                requireSamePassword(pass, pass2);
                staffService.create(data, pass.getText());
            } else {
                staffService.update(existing.getId(), data);
            }
        });
    }

    private static void requireSamePassword(PasswordField a, PasswordField b) {
        if (!a.getText().equals(b.getText())) {
            throw new BusinessRuleException("Girilen şifreler aynı değil.");
        }
    }

    private static Dormitory createNoDormitory() {
        Dormitory none = new Dormitory();
        none.setName("(Yok)");
        return none;
    }
}
