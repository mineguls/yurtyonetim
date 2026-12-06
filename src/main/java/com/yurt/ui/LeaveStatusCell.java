package com.yurt.ui;

import com.yurt.model.LeaveStatus;
import javafx.scene.control.TableCell;

import java.util.Locale;

/** İzin durumunu Türkçe adı ve duruma özgü renkle gösteren tablo hücresi. */
public class LeaveStatusCell<S> extends TableCell<S, LeaveStatus> {

    private static final String PREFIX = "status-";

    @Override
    protected void updateItem(LeaveStatus status, boolean empty) {
        super.updateItem(status, empty);
        getStyleClass().removeIf(c -> c.startsWith(PREFIX));
        if (empty || status == null) {
            setText(null);
        } else {
            setText(status.getDisplayName());
            getStyleClass().add(PREFIX + status.name().toLowerCase(Locale.ROOT));
        }
    }
}
