package com.yurt.ui;

import com.yurt.model.Gender;
import com.yurt.model.Student;
import com.yurt.service.BusinessRuleException;
import com.yurt.service.PasswordPolicy;
import com.yurt.service.StudentService;
import com.yurt.service.StudentService.StudentData;
import com.yurt.service.StudentService.StudentSummary;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/** Öğrenciler görünümü (students-view.fxml): kayıt, düzenleme, şifre sıfırlama, aktif/pasif. */
public class StudentsController {

    private static final Locale TR = Locale.forLanguageTag("tr");

    @FXML private TextField searchField;
    @FXML private CheckBox showInactiveCheck;
    @FXML private TableView<StudentSummary> studentTable;
    @FXML private TableColumn<StudentSummary, String> noColumn;
    @FXML private TableColumn<StudentSummary, String> nameColumn;
    @FXML private TableColumn<StudentSummary, String> departmentColumn;
    @FXML private TableColumn<StudentSummary, Integer> classColumn;
    @FXML private TableColumn<StudentSummary, String> genderColumn;
    @FXML private TableColumn<StudentSummary, String> emailColumn;
    @FXML private TableColumn<StudentSummary, String> roomColumn;
    @FXML private TableColumn<StudentSummary, String> statusColumn;
    @FXML private Label summaryLabel;
    @FXML private Button toggleActiveButton;
    @FXML private Button resetPasswordButton;
    @FXML private Button editButton;

    private final StudentService studentService = new StudentService();
    private final FilteredList<StudentSummary> filtered = new FilteredList<>(FXCollections.observableArrayList());

    @FXML
    private void initialize() {
        noColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().student().getStudentNo()));
        nameColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().student().getFullName()));
        departmentColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().student().getDepartment()));
        classColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().student().getClassYear()));
        genderColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().student().getGender().getDisplayName()));
        emailColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().student().getEmail()));
        roomColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().isPlaced() ? c.getValue().roomLabel() : "-"));
        statusColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().student().isActive() ? "Aktif" : "Pasif"));

        // Sütunları tablo genişliğine sığdır (yatay kaydırma çubuğu çıkmasın)
        studentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        studentTable.setItems(filtered);
        studentTable.setRowFactory(tv -> {
            TableRow<StudentSummary> row = new TableRow<>() {
                @Override
                protected void updateItem(StudentSummary s, boolean empty) {
                    super.updateItem(s, empty);
                    getStyleClass().remove("row-inactive");
                    if (!empty && s != null && !s.student().isActive()) getStyleClass().add("row-inactive");
                }
            };
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) onEdit();
            });
            return row;
        });

        searchField.textProperty().addListener((obs, o, n) -> applyFilter());
        showInactiveCheck.selectedProperty().addListener((obs, o, n) -> applyFilter());

        editButton.disableProperty().bind(studentTable.getSelectionModel().selectedItemProperty().isNull());
        resetPasswordButton.disableProperty().bind(studentTable.getSelectionModel().selectedItemProperty().isNull());
        toggleActiveButton.disableProperty().bind(studentTable.getSelectionModel().selectedItemProperty().isNull());
        studentTable.getSelectionModel().selectedItemProperty().addListener((obs, o, s) -> updateToggleButton(s));

        onRefresh();
    }

    @FXML
    private void onRefresh() {
        UiTasks.run(studentService::getStudents, list -> {
            ((javafx.collections.ObservableList<StudentSummary>) filtered.getSource()).setAll(list);
            applyFilter();
        });
    }

    private void applyFilter() {
        String q = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(TR);
        boolean showInactive = showInactiveCheck.isSelected();
        filtered.setPredicate(s -> {
            Student st = s.student();
            if (!showInactive && !st.isActive()) return false;
            if (q.isEmpty()) return true;
            return (st.getFullName() + " " + st.getStudentNo() + " " + st.getDepartment() + " " + st.getEmail())
                    .toLowerCase(TR).contains(q);
        });
        List<StudentSummary> all = filtered.getSource().stream().map(StudentSummary.class::cast).toList();
        long active = all.stream().filter(s -> s.student().isActive()).count();
        long placed = all.stream().filter(StudentSummary::isPlaced).count();
        summaryLabel.setText(filtered.size() + " gösteriliyor  •  Toplam: " + all.size()
                + " (aktif " + active + ", yurtta kalan " + placed + ")");
    }

    private void updateToggleButton(StudentSummary s) {
        boolean active = s == null || s.student().isActive();
        toggleActiveButton.setText(active ? "Pasifleştir" : "Aktifleştir");
        toggleActiveButton.getStyleClass().removeAll("danger-button", "success-button");
        toggleActiveButton.getStyleClass().add(active ? "danger-button" : "success-button");
    }

    @FXML
    private void onAdd() {
        if (showForm(null)) onRefresh();
    }

    @FXML
    private void onEdit() {
        StudentSummary s = studentTable.getSelectionModel().getSelectedItem();
        if (s != null && showForm(s.student())) onRefresh();
    }

    @FXML
    private void onResetPassword() {
        StudentSummary s = studentTable.getSelectionModel().getSelectedItem();
        if (s == null) return;
        FormDialog form = new FormDialog(studentTable, "Şifre Sıfırla - " + s.student().getFullName());
        PasswordField pass = form.add("Yeni şifre:", new PasswordField());
        PasswordField pass2 = form.add("Yeni şifre (tekrar):", new PasswordField());
        form.addNote("En az " + PasswordPolicy.MIN_LENGTH + " karakter. Yeni şifreyi öğrenciye güvenli bir yolla iletin.");
        if (form.showAndSave(() -> {
            requireSamePassword(pass, pass2);
            studentService.resetPassword(s.student().getId(), pass.getText());
        })) {
            Dialogs.info(s.student().getFullName() + " için yeni şifre kaydedildi.");
        }
    }

    @FXML
    private void onToggleActive() {
        StudentSummary s = studentTable.getSelectionModel().getSelectedItem();
        if (s == null) return;
        boolean activate = !s.student().isActive();
        String question = activate
                ? s.student().getFullName() + " adlı öğrencinin hesabı aktifleştirilsin mi?"
                : s.student().getFullName() + " adlı öğrencinin hesabı pasifleştirilsin mi? Pasif hesap sisteme giriş yapamaz.";
        if (!Dialogs.confirm(question)) return;
        UiTasks.runVoid(() -> studentService.setActive(s.student().getId(), activate), this::onRefresh);
    }

    /** Yeni kayıt (existing == null) veya düzenleme formu. Kayıt yapıldıysa true döner. */
    private boolean showForm(Student existing) {
        boolean isNew = existing == null;
        FormDialog form = new FormDialog(studentTable, isNew ? "Yeni Öğrenci" : "Öğrenciyi Düzenle");

        TextField studentNo = form.add("Öğrenci no:", new TextField(isNew ? "" : existing.getStudentNo()));
        TextField firstName = form.add("Ad:", new TextField(isNew ? "" : existing.getFirstName()));
        TextField lastName = form.add("Soyad:", new TextField(isNew ? "" : existing.getLastName()));
        ComboBox<Gender> gender = form.add("Cinsiyet:", new ComboBox<>(FXCollections.observableArrayList(Gender.values())));
        gender.setButtonCell(genderCell());
        gender.setCellFactory(lv -> genderCell());
        gender.setValue(isNew ? null : existing.getGender());
        TextField department = form.add("Bölüm:", new TextField(isNew ? "" : existing.getDepartment()));
        Spinner<Integer> classYear = form.add("Sınıf:", FormDialog.intSpinner(1, 7, isNew ? 1 : existing.getClassYear()));
        DatePicker birthDate = form.add("Doğum tarihi:", new DatePicker(isNew ? null : existing.getBirthDate()));
        birthDate.setConverter(dateConverter());
        birthDate.setPromptText("gg.aa.yyyy (isteğe bağlı)");
        TextField email = form.add("E-posta:", new TextField(isNew ? "" : existing.getEmail()));
        TextField phone = form.add("Telefon:", new TextField(isNew || existing.getPhone() == null ? "" : existing.getPhone()));
        phone.setPromptText("isteğe bağlı");
        TextField username = form.add("Kullanıcı adı:", new TextField(isNew ? "" : existing.getUsername()));

        PasswordField pass;
        PasswordField pass2;
        if (isNew) {
            pass = form.add("Başlangıç şifresi:", new PasswordField());
            pass2 = form.add("Şifre (tekrar):", new PasswordField());
            form.addNote("Kullanıcı adında Türkçe karakter kullanılamaz (örn. ayse.celik). Şifre en az "
                    + PasswordPolicy.MIN_LENGTH + " karakter olmalıdır.");
            // Kullanıcı adı boşsa ad ve soyaddan öneri üret
            Runnable suggest = () -> {
                if (username.getText().isBlank() || username.getUserData() != null) {
                    String s = suggestUsername(firstName.getText(), lastName.getText());
                    username.setText(s);
                    username.setUserData("auto");
                }
            };
            firstName.textProperty().addListener((o, a, b) -> suggest.run());
            lastName.textProperty().addListener((o, a, b) -> suggest.run());
            username.setOnKeyTyped(e -> username.setUserData(null)); // Elle yazılınca öneriyi bırak
        } else {
            pass = null;
            pass2 = null;
            form.addNote("Şifre bu formdan değiştirilmez; 'Şifre Sıfırla' butonunu kullanın.");
        }

        return form.showAndSave(() -> {
            StudentData data = new StudentData(username.getText(), firstName.getText(), lastName.getText(),
                    email.getText(), phone.getText(), studentNo.getText(), department.getText(),
                    FormDialog.value(classYear), gender.getValue(), birthDate.getValue());
            if (isNew) {
                requireSamePassword(pass, pass2);
                studentService.create(data, pass.getText());
            } else {
                studentService.update(existing.getId(), data);
            }
        });
    }

    private static void requireSamePassword(PasswordField a, PasswordField b) {
        if (!a.getText().equals(b.getText())) {
            throw new BusinessRuleException("Girilen şifreler aynı değil.");
        }
    }

    /** "Ayşe", "Çelik" → "ayse.celik" (Türkçe karakterler sadeleştirilir). */
    static String suggestUsername(String first, String last) {
        String base = (first.trim() + "." + last.trim()).toLowerCase(TR)
                .replace('ç', 'c').replace('ğ', 'g').replace('ı', 'i').replace('ö', 'o')
                .replace('ş', 's').replace('ü', 'u').replaceAll("\\s+", "")
                .replaceAll("[^a-z0-9._-]", "");
        return base.equals(".") ? "" : base;
    }

    private static ListCell<Gender> genderCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Gender g, boolean empty) {
                super.updateItem(g, empty);
                setText(empty || g == null ? null : g.getDisplayName());
            }
        };
    }

    private static StringConverter<LocalDate> dateConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(LocalDate date) {
                return date == null ? "" : Formats.DATE.format(date);
            }

            @Override
            public LocalDate fromString(String text) {
                if (text == null || text.isBlank()) return null;
                try {
                    return LocalDate.parse(text.trim(), Formats.DATE);
                } catch (DateTimeParseException e) {
                    return null;
                }
            }
        };
    }
}
