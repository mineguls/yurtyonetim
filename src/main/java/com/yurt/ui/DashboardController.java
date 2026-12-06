package com.yurt.ui;

import com.yurt.model.Dormitory;
import com.yurt.model.LeaveRequest;
import com.yurt.service.DashboardService;
import com.yurt.service.DashboardService.StaffDashboard;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Personel "Genel Bakış" ekranı (dashboard-view.fxml).
 * <p>
 * Tek bir öne çıkan sayı (doluluk oranı), dört gösterge kutusu, bina başına doluluk çubukları
 * (meter) ve son bekleyen izin talepleri. Çubuk rengi doluluk seviyesini gösterir; seviye ayrıca
 * yazıyla da belirtilir (renk tek başına bilgi taşımaz).
 */
public class DashboardController {

    /** Bu oranın üzerindeki binalar "Neredeyse dolu" sayılır. */
    private static final double WARNING_RATIO = 0.9;

    @FXML private Label updatedLabel;
    @FXML private Label occupancyValue;
    @FXML private Label occupancyDetail;
    @FXML private Label freeBedsValue;
    @FXML private Label unplacedValue;
    @FXML private Label pendingValue;
    @FXML private Label onLeaveValue;
    @FXML private VBox meterList;
    @FXML private VBox pendingList;

    private final DashboardService dashboardService = new DashboardService();

    @FXML
    private void initialize() {
        onRefresh();
    }

    @FXML
    private void onRefresh() {
        UiTasks.run(dashboardService::getStaffDashboard, this::show);
    }

    @FXML
    private void onShowAllLeaves() {
        HomeController.openView("staff-leave-view.fxml");
    }

    private void show(StaffDashboard d) {
        occupancyValue.setText(d.capacity() == 0 ? "-" : "%" + d.occupancyPercent());
        occupancyDetail.setText(d.occupied() + " / " + d.capacity() + " yatak dolu");
        freeBedsValue.setText(String.valueOf(d.freeBeds()));
        unplacedValue.setText(String.valueOf(d.unplacedStudents()));
        pendingValue.setText(String.valueOf(d.pendingLeaves()));
        onLeaveValue.setText(String.valueOf(d.onLeaveToday()));
        updatedLabel.setText("Güncellendi: " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));

        meterList.getChildren().clear();
        if (d.dormitories().isEmpty()) {
            meterList.getChildren().add(mutedLabel("Kayıtlı bina yok."));
        }
        for (Dormitory dorm : d.dormitories()) {
            meterList.getChildren().add(meterRow(dorm));
        }

        pendingList.getChildren().clear();
        if (d.latestPending().isEmpty()) {
            pendingList.getChildren().add(mutedLabel("Bekleyen izin talebi yok."));
        }
        for (LeaveRequest r : d.latestPending()) {
            pendingList.getChildren().add(pendingRow(r));
        }
        if (d.pendingLeaves() > d.latestPending().size()) {
            pendingList.getChildren().add(mutedLabel("ve " + (d.pendingLeaves() - d.latestPending().size()) + " talep daha"));
        }
    }

    /** Bina adı · doluluk çubuğu · rakam (+ gerekiyorsa seviye etiketi). */
    private GridPane meterRow(Dormitory dorm) {
        int cap = dorm.getTotalCapacity();
        int occ = dorm.getOccupancy();
        double ratio = cap == 0 ? 0 : Math.min(1.0, (double) occ / cap);
        String severity = cap > 0 && occ >= cap ? "full" : ratio >= WARNING_RATIO ? "warning" : "normal";

        Label name = new Label(dorm.getName());
        name.setMinWidth(Region.USE_PREF_SIZE);

        // Çubuk: aynı rengin açık tonundaki iz üzerinde doluluk kadar dolgu
        Region track = new Region();
        track.getStyleClass().addAll("meter-track", "meter-" + severity);
        Region fill = new Region();
        fill.getStyleClass().addAll("meter-fill", "meter-" + severity);
        StackPane bar = new StackPane(track, fill);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setMinHeight(10);
        bar.setPrefHeight(10);
        bar.setMaxHeight(10);
        fill.maxWidthProperty().bind(bar.widthProperty().multiply(ratio));
        fill.setVisible(ratio > 0);

        Label figure = new Label(cap == 0 ? "Müsait oda yok" : occ + " / " + cap + "  (%" + Math.round(ratio * 100) + ")");
        figure.setMinWidth(Region.USE_PREF_SIZE);
        HBox figureBox = new HBox(8, figure);
        figureBox.setAlignment(Pos.CENTER_RIGHT);
        if (!severity.equals("normal")) {
            Circle dot = new Circle(4);
            dot.getStyleClass().addAll("severity-dot", "meter-" + severity);
            Label text = new Label(severity.equals("full") ? "Dolu" : "Neredeyse dolu");
            text.getStyleClass().add("muted");
            HBox tag = new HBox(4, dot, text);
            tag.setAlignment(Pos.CENTER_LEFT);
            figureBox.getChildren().add(0, tag);
        }

        GridPane row = new GridPane();
        row.setHgap(12);
        ColumnConstraints c1 = new ColumnConstraints(140);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setHgrow(Priority.ALWAYS);
        // Rakam sütunu sabit genişlikte: çubuklar her satırda aynı uzunlukta ve hizalı kalır
        ColumnConstraints c3 = new ColumnConstraints(140);
        row.getColumnConstraints().addAll(c1, c2, c3);
        row.add(name, 0, 0);
        row.add(bar, 1, 0);
        row.add(figureBox, 2, 0);

        Tooltip tip = new Tooltip(dorm.getName() + " (" + dorm.getGender().getDisplayName() + ")\n"
                + dorm.getRoomCount() + " oda, " + cap + " yatak (müsait odalar)\n"
                + occ + " öğrenci kalıyor, " + Math.max(0, cap - occ) + " boş yatak");
        tip.setShowDelay(Duration.millis(200));
        Tooltip.install(row, tip);
        return row;
    }

    private HBox pendingRow(LeaveRequest r) {
        Label who = new Label(r.getStudentName());
        who.getStyleClass().add("notification-title");
        Label when = new Label(Formats.period(r.getStartDate(), r.getEndDate()) + " · " + r.getDayCount() + " gün · " + r.getDestination());
        when.getStyleClass().add("muted");
        VBox text = new VBox(2, who, when);
        HBox row = new HBox(text);
        row.getStyleClass().add("pending-row");
        return row;
    }

    private static Label mutedLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        return l;
    }
}
