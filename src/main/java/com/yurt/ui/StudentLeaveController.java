package com.yurt.ui;

import com.yurt.model.LeaveRequest;
import com.yurt.model.LeaveStatus;
import com.yurt.service.LeaveRequestService;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/** Öğrencinin "İzin Taleplerim" görünümü (student-leave-view.fxml). */
public class StudentLeaveController {

    @FXML private DatePicker startPicker;
    @FXML private DatePicker endPicker;
    @FXML private TextField destinationField;
    @FXML private TextArea reasonArea;
    @FXML private Label dayCountLabel;
    @FXML private Button submitButton;

    @FXML private TableView<LeaveRequest> requestTable;
    @FXML private TableColumn<LeaveRequest, String> periodColumn;
    @FXML private TableColumn<LeaveRequest, Long> daysColumn;
    @FXML private TableColumn<LeaveRequest, String> destinationColumn;
    @FXML private TableColumn<LeaveRequest, LeaveStatus> statusColumn;
    @FXML private TableColumn<LeaveRequest, String> noteColumn;
    @FXML private TableColumn<LeaveRequest, String> createdColumn;
    @FXML private Button cancelButton;

    private final LeaveRequestService leaveService = LeaveRequestService.createDefault();

    @FXML
    private void initialize() {
        setupDatePickers();

        periodColumn.setCellValueFactory(c -> new SimpleStringProperty(
                Formats.period(c.getValue().getStartDate(), c.getValue().getEndDate())));
        daysColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getDayCount()));
        destinationColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDestination()));
        statusColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getStatus()));
        statusColumn.setCellFactory(col -> new LeaveStatusCell<>());
        noteColumn.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getReviewNote() == null ? "" : c.getValue().getReviewNote()));
        createdColumn.setCellValueFactory(c -> new SimpleStringProperty(Formats.dateTime(c.getValue().getCreatedAt())));

        // İptal butonu: State nesnesi iptale izin veriyorsa aktif
        cancelButton.setDisable(true);
        requestTable.getSelectionModel().selectedItemProperty().addListener((obs, o, r) ->
                cancelButton.setDisable(r == null || !r.canCancel()));

        refresh();
    }

    /** Türkçe tarih biçimi, geçmiş günleri kapatma ve gün sayısı göstergesi. */
    private void setupDatePickers() {
        StringConverter<LocalDate> converter = new StringConverter<>() {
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
        startPicker.setConverter(converter);
        endPicker.setConverter(converter);

        startPicker.setDayCellFactory(p -> disableBefore(LocalDate.now()));
        endPicker.setDayCellFactory(p -> disableBefore(
                startPicker.getValue() != null ? startPicker.getValue() : LocalDate.now()));

        startPicker.valueProperty().addListener((obs, o, start) -> {
            if (start != null && (endPicker.getValue() == null || endPicker.getValue().isBefore(start))) {
                endPicker.setValue(start);
            }
            updateDayCount();
        });
        endPicker.valueProperty().addListener((obs, o, n) -> updateDayCount());
        updateDayCount();
    }

    private static DateCell disableBefore(LocalDate min) {
        return new DateCell() {
            @Override
            public void updateItem(LocalDate item, boolean empty) {
                super.updateItem(item, empty);
                setDisable(empty || item.isBefore(min));
            }
        };
    }

    private void updateDayCount() {
        LocalDate s = startPicker.getValue();
        LocalDate e = endPicker.getValue();
        if (s == null || e == null || e.isBefore(s)) {
            dayCountLabel.setText("En fazla " + LeaveRequestService.MAX_DAYS + " günlük izin talep edilebilir.");
        } else {
            long days = ChronoUnit.DAYS.between(s, e) + 1;
            dayCountLabel.setText("Toplam " + days + " gün");
        }
    }

    @FXML
    private void onSubmit() {
        LocalDate start = startPicker.getValue();
        LocalDate end = endPicker.getValue();
        String destination = destinationField.getText();
        String reason = reasonArea.getText();

        submitButton.setDisable(true);
        UiTasks.run(() -> leaveService.createRequest(start, end, destination, reason), created -> {
            submitButton.setDisable(false);
            clearForm();
            refresh();
            Dialogs.info("İzin talebiniz oluşturuldu (" + Formats.period(created.getStartDate(), created.getEndDate())
                    + "). Personel onayı bekleniyor.");
        }, ex -> {
            submitButton.setDisable(false);
            Dialogs.error(ex);
        });
    }

    @FXML
    private void onCancel() {
        LeaveRequest r = requestTable.getSelectionModel().getSelectedItem();
        if (r == null) return;
        if (!Dialogs.confirm(Formats.period(r.getStartDate(), r.getEndDate())
                + " tarihli izin talebiniz iptal edilsin mi?")) {
            return;
        }
        UiTasks.run(() -> leaveService.cancel(r.getId()), cancelled -> refresh());
    }

    private void refresh() {
        UiTasks.run(leaveService::getMyRequests, list -> {
            requestTable.setItems(FXCollections.observableArrayList(list));
            cancelButton.setDisable(true);
        });
    }

    private void clearForm() {
        startPicker.setValue(null);
        endPicker.setValue(null);
        destinationField.clear();
        reasonArea.clear();
    }
}
