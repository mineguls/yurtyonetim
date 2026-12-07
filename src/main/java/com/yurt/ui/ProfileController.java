package com.yurt.ui;

import com.yurt.model.Staff;
import com.yurt.model.Student;
import com.yurt.model.User;
import com.yurt.service.ProfileService;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

/**
 * "Profilim" görünümü (profile-view.fxml).
 * Resmi bilgiler salt okunur gösterilir; kullanıcı yalnızca e-posta, telefon ve adresini güncelleyebilir.
 */
public class ProfileController {

    @FXML private Label officialInfoLabel;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private TextArea addressArea;

    private final ProfileService profileService = new ProfileService();

    @FXML
    private void initialize() {
        UiTasks.run(profileService::getMyProfile, this::show);
    }

    private void show(User u) {
        StringBuilder sb = new StringBuilder()
                .append("Ad Soyad: ").append(u.getFullName())
                .append("\nKullanıcı adı: ").append(u.getUsername());
        switch (u) {
            case Student s -> sb.append("\nÖğrenci no: ").append(s.getStudentNo())
                    .append("\nBölüm: ").append(s.getDepartment()).append("  •  ").append(s.getClassYear()).append(". sınıf")
                    .append("\nCinsiyet: ").append(s.getGender().getDisplayName())
                    .append(s.getBirthDate() == null ? "" : "\nDoğum tarihi: " + Formats.date(s.getBirthDate()));
            case Staff st -> sb.append("\nSicil no: ").append(st.getEmployeeNo())
                    .append("\nUnvan: ").append(st.getTitle());
            default -> { }
        }
        officialInfoLabel.setText(sb.toString());
        emailField.setText(u.getEmail());
        phoneField.setText(u.getPhone() == null ? "" : u.getPhone());
        addressArea.setText(u.getAddress() == null ? "" : u.getAddress());
    }

    @FXML
    private void onSave() {
        String email = emailField.getText();
        String phone = phoneField.getText();
        String address = addressArea.getText();
        UiTasks.run(() -> profileService.updateMyContact(email, phone, address), updated -> {
            show(updated);
            Dialogs.info("İletişim bilgileriniz güncellendi.");
        });
    }
}
