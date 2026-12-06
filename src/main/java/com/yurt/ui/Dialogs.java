package com.yurt.ui;

import com.yurt.model.state.InvalidStateTransitionException;
import com.yurt.security.AuthenticationException;
import com.yurt.service.BusinessRuleException;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;

/** Türkçe bilgi / hata / onay pencereleri. */
public final class Dialogs {

    private static final ButtonType YES = new ButtonType("Evet", ButtonBar.ButtonData.YES);
    private static final ButtonType NO = new ButtonType("Vazgeç", ButtonBar.ButtonData.NO);

    private Dialogs() {
    }

    public static void info(String message) {
        UiTasks.onFx(() -> {
            Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
            alert.setTitle("Bilgi");
            alert.setHeaderText(null);
            alert.showAndWait();
        });
    }

    public static void error(String message) {
        UiTasks.onFx(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
            alert.setTitle("Hata");
            alert.setHeaderText(null);
            alert.showAndWait();
        });
    }

    /** Hatayı kullanıcıya anlaşılır bir mesajla gösterir. */
    public static void error(Throwable ex) {
        error(toUserMessage(ex));
    }

    /** Evet/Vazgeç onayı ister; Evet seçilirse true döner. JavaFX iş parçacığında çağrılmalıdır. */
    public static boolean confirm(String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, YES, NO);
        alert.setTitle("Onay");
        alert.setHeaderText(null);
        return alert.showAndWait().filter(b -> b == YES).isPresent();
    }

    /** İş kuralı hatalarının mesajını olduğu gibi, beklenmeyen hataları genel bir mesajla döndürür. */
    public static String toUserMessage(Throwable ex) {
        if (ex instanceof BusinessRuleException || ex instanceof AuthenticationException
                || ex instanceof InvalidStateTransitionException || ex instanceof IllegalStateException) {
            return ex.getMessage();
        }
        ex.printStackTrace();
        return "Beklenmeyen bir hata oluştu: " + ex.getMessage();
    }
}
