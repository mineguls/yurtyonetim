package com.yurt.ui;

import com.yurt.model.LeaveRequest;
import com.yurt.model.LeaveStatus;
import com.yurt.model.Placement;
import com.yurt.model.Student;
import com.yurt.service.StudentService.StudentDetail;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

import java.net.URL;

/** Personel için öğrenci detay penceresi: kişisel bilgiler, oda geçmişi ve izin geçmişi. */
final class StudentDetailDialog {

    private StudentDetailDialog() {
    }

    static void show(Node owner, StudentDetail detail) {
        Student s = detail.student();
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Öğrenci Detayı - " + s.getFullName());
        dialog.setHeaderText(null);
        if (owner != null && owner.getScene() != null) {
            dialog.initOwner(owner.getScene().getWindow());
        }
        URL css = StudentDetailDialog.class.getResource("/com/yurt/ui/styles.css");
        if (css != null) {
            dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
        }

        Label info = new Label(
                s.getFullName() + "  •  " + s.getStudentNo() + "  •  " + (s.isActive() ? "Aktif" : "Pasif") + " hesap"
                        + "\nBölüm: " + s.getDepartment() + "  •  " + s.getClassYear() + ". sınıf  •  "
                        + s.getGender().getDisplayName()
                        + (s.getBirthDate() == null ? "" : "  •  Doğum: " + Formats.date(s.getBirthDate()))
                        + "\nE-posta: " + s.getEmail() + "  •  Telefon: " + orDash(s.getPhone())
                        + "\nAdres: " + orDash(s.getAddress())
                        + "\nKullanıcı adı: " + s.getUsername()
                        + "\nŞu anki oda: " + detail.activePlacement().map(Placement::getRoomLabel).orElse("Yerleşimi yok"));
        info.setWrapText(true);

        long approved = detail.leaveRequests().stream().filter(r -> r.getStatus() == LeaveStatus.APPROVED).count();
        long approvedDays = detail.leaveRequests().stream().filter(r -> r.getStatus() == LeaveStatus.APPROVED)
                .mapToLong(LeaveRequest::getDayCount).sum();
        Label leaveTitle = new Label("İzin Geçmişi (" + detail.leaveRequests().size() + " talep, "
                + approved + " onaylı / toplam " + approvedDays + " gün)");
        leaveTitle.getStyleClass().add("notification-title");

        Label placementTitle = new Label("Oda Geçmişi");
        placementTitle.getStyleClass().add("notification-title");

        VBox box = new VBox(10, info, leaveTitle, leaveTable(detail), placementTitle, placementTable(detail));
        box.setPrefWidth(720);
        dialog.getDialogPane().setContent(box);
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Kapat", ButtonType.CLOSE.getButtonData()));
        dialog.showAndWait();
    }

    private static TableView<LeaveRequest> leaveTable(StudentDetail detail) {
        TableView<LeaveRequest> table = new TableView<>(FXCollections.observableArrayList(detail.leaveRequests()));
        TableColumn<LeaveRequest, String> period = new TableColumn<>("Tarihler");
        period.setCellValueFactory(c -> new SimpleStringProperty(Formats.period(c.getValue().getStartDate(), c.getValue().getEndDate())));
        TableColumn<LeaveRequest, Long> days = new TableColumn<>("Gün");
        days.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getDayCount()));
        TableColumn<LeaveRequest, String> dest = new TableColumn<>("Yer");
        dest.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDestination()));
        TableColumn<LeaveRequest, String> reason = new TableColumn<>("Gerekçe");
        reason.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getReason()));
        TableColumn<LeaveRequest, LeaveStatus> status = new TableColumn<>("Durum");
        status.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getStatus()));
        status.setCellFactory(col -> new LeaveStatusCell<>());
        TableColumn<LeaveRequest, String> note = new TableColumn<>("Karar açıklaması");
        note.setCellValueFactory(c -> new SimpleStringProperty(orDash(c.getValue().getReviewNote())));
        table.getColumns().addAll(java.util.List.of(period, days, dest, reason, status, note));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("İzin talebi yok."));
        table.setPrefHeight(200);
        return table;
    }

    private static TableView<Placement> placementTable(StudentDetail detail) {
        TableView<Placement> table = new TableView<>(FXCollections.observableArrayList(detail.placements()));
        TableColumn<Placement, String> room = new TableColumn<>("Oda");
        room.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRoomLabel()));
        TableColumn<Placement, String> start = new TableColumn<>("Başlangıç");
        start.setCellValueFactory(c -> new SimpleStringProperty(Formats.date(c.getValue().getStartDate())));
        TableColumn<Placement, String> end = new TableColumn<>("Bitiş");
        end.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getEndDate() == null ? "Devam ediyor" : Formats.date(c.getValue().getEndDate())));
        table.getColumns().addAll(java.util.List.of(room, start, end));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("Yerleşim kaydı yok."));
        table.setPrefHeight(120);
        return table;
    }

    private static String orDash(String s) {
        return s == null || s.isBlank() ? "-" : s;
    }
}
