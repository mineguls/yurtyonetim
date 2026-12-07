package com.yurt.ui;

import com.yurt.model.LeaveRequest;
import com.yurt.model.LeaveStatus;
import com.yurt.service.LeaveRequestService;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Personelin "İzin Talepleri" görünümü (staff-leave-view.fxml). */
public class StaffLeaveController {

    /** Durum filtresi seçeneği; status null ise "Tümü". */
    private record StatusFilter(LeaveStatus status, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    @FXML private ComboBox<StatusFilter> statusFilter;
    @FXML private DatePicker fromPicker;
    @FXML private DatePicker toPicker;
    @FXML private Label modeLabel;
    @FXML private TableView<LeaveRequest> requestTable;
    @FXML private TableColumn<LeaveRequest, String> studentNoColumn;
    @FXML private TableColumn<LeaveRequest, String> studentNameColumn;
    @FXML private TableColumn<LeaveRequest, String> periodColumn;
    @FXML private TableColumn<LeaveRequest, Long> daysColumn;
    @FXML private TableColumn<LeaveRequest, String> destinationColumn;
    @FXML private TableColumn<LeaveRequest, LeaveStatus> statusColumn;
    @FXML private TableColumn<LeaveRequest, String> reviewerColumn;
    @FXML private Label detailLabel;
    @FXML private TextArea noteArea;
    @FXML private Button approveButton;
    @FXML private Button rejectButton;

    private final LeaveRequestService leaveService = LeaveRequestService.createDefault();

    @FXML
    private void initialize() {
        studentNoColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStudentNo()));
        studentNameColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStudentName()));
        periodColumn.setCellValueFactory(c -> new SimpleStringProperty(
                Formats.period(c.getValue().getStartDate(), c.getValue().getEndDate())));
        daysColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getDayCount()));
        destinationColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDestination()));
        statusColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getStatus()));
        statusColumn.setCellFactory(col -> new LeaveStatusCell<>());
        reviewerColumn.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getReviewerName() == null ? "-" : c.getValue().getReviewerName()));

        List<StatusFilter> filters = new ArrayList<>();
        for (LeaveStatus s : LeaveStatus.values()) {
            filters.add(new StatusFilter(s, s.getDisplayName()));
        }
        filters.add(new StatusFilter(null, "Tümü"));
        statusFilter.setItems(FXCollections.observableArrayList(filters));

        fromPicker.setConverter(Formats.dateConverter());
        toPicker.setConverter(Formats.dateConverter());
        fromPicker.setValue(LocalDate.now());
        toPicker.setValue(LocalDate.now().plusDays(7));

        requestTable.getSelectionModel().selectedItemProperty().addListener((obs, o, r) -> showDetail(r));
        showDetail(null);

        // Not: FXML onAction, initialize() içindeki ilk setValue'da tetiklenmez; bu yüzden listener kullanılır
        statusFilter.valueProperty().addListener((obs, o, n) -> onRefresh());
        statusFilter.setValue(filters.getFirst()); // Varsayılan: Beklemede (listener listeyi yükler)
    }

    /** Seçili talebin ayrıntısını gösterir; butonları State nesnesine göre açar/kapatır. */
    private void showDetail(LeaveRequest r) {
        noteArea.clear();
        if (r == null) {
            detailLabel.setText("Değerlendirmek için listeden bir talep seçin.");
            approveButton.setDisable(true);
            rejectButton.setDisable(true);
            noteArea.setDisable(true);
            return;
        }
        StringBuilder sb = new StringBuilder()
                .append(r.getStudentName()).append(" (").append(r.getStudentNo()).append(")  •  ")
                .append(Formats.period(r.getStartDate(), r.getEndDate())).append(" (").append(r.getDayCount()).append(" gün)  •  ")
                .append(r.getDestination())
                .append("\nGerekçe: ").append(r.getReason());
        if (r.getReviewNote() != null) {
            sb.append("\nDeğerlendirme notu: ").append(r.getReviewNote());
        }
        detailLabel.setText(sb.toString());

        approveButton.setDisable(!r.canApprove());
        rejectButton.setDisable(!r.canReject());
        noteArea.setDisable(!r.canApprove() && !r.canReject());
    }

    @FXML
    private void onRefresh() {
        StatusFilter filter = statusFilter.getValue();
        LeaveStatus status = filter == null ? null : filter.status();
        UiTasks.run(() -> leaveService.getRequests(status), list -> {
            requestTable.setItems(FXCollections.observableArrayList(list));
            modeLabel.setText((filter == null ? "Tümü" : filter.label()) + ": " + list.size() + " talep");
            showDetail(null);
        });
    }

    /** Seçilen tarih aralığında (en az bir gün) onaylı izni olan öğrencileri listeler. */
    @FXML
    private void onListOnLeave() {
        LocalDate from = fromPicker.getValue();
        LocalDate to = toPicker.getValue();
        UiTasks.run(() -> leaveService.getOnLeaveBetween(from, to), list -> {
            requestTable.setItems(FXCollections.observableArrayList(list));
            long students = list.stream().map(LeaveRequest::getStudentId).distinct().count();
            modeLabel.setText(Formats.period(from, to) + " arasında izinli: " + students + " öğrenci");
            showDetail(null);
        });
    }

    @FXML
    private void onApprove() {
        review("onaylansın", r -> leaveService.approve(r.getId(), noteArea.getText()));
    }

    @FXML
    private void onReject() {
        review("reddedilsin", r -> leaveService.reject(r.getId(), noteArea.getText()));
    }

    private void review(String verb, Function<LeaveRequest, LeaveRequest> action) {
        LeaveRequest r = requestTable.getSelectionModel().getSelectedItem();
        if (r == null) return;
        if (!Dialogs.confirm(r.getStudentName() + " adlı öğrencinin "
                + Formats.period(r.getStartDate(), r.getEndDate()) + " tarihli izin talebi " + verb + " mı?")) {
            return;
        }
        UiTasks.run(() -> action.apply(r), updated -> {
            onRefresh();
            Dialogs.info("Talep '" + updated.getStatus().getDisplayName() + "' olarak kaydedildi; öğrenciye bildirim gönderildi.");
        });
    }
}
