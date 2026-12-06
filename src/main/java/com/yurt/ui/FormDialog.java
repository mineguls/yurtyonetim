package com.yurt.ui;

import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

import java.net.URL;

/**
 * Etiket + alan satırlarından oluşan basit form penceresi.
 * <p>
 * "Kaydet"e basıldığında verilen kaydetme işlemi çalıştırılır; iş kuralı hatası olursa
 * mesaj gösterilir ve pencere açık kalır (kullanıcı girdiklerini kaybetmez).
 */
public class FormDialog {

    private static final ButtonType SAVE = new ButtonType("Kaydet", ButtonBar.ButtonData.OK_DONE);
    private static final ButtonType CANCEL = new ButtonType("Vazgeç", ButtonBar.ButtonData.CANCEL_CLOSE);

    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final GridPane grid = new GridPane();
    private int row = 0;

    /**
     * @param owner pencerenin sahibi olacak düğüm (ortalamak ve modal yapmak için)
     * @param title pencere başlığı
     */
    public FormDialog(Node owner, String title) {
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        if (owner != null && owner.getScene() != null) {
            dialog.initOwner(owner.getScene().getWindow());
        }
        grid.setHgap(10);
        grid.setVgap(8);
        ColumnConstraints labels = new ColumnConstraints();
        labels.setMinWidth(120);
        ColumnConstraints fields = new ColumnConstraints();
        fields.setHgrow(Priority.ALWAYS);
        fields.setPrefWidth(280);
        grid.getColumnConstraints().addAll(labels, fields);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(SAVE, CANCEL);
        URL css = FormDialog.class.getResource("/com/yurt/ui/styles.css");
        if (css != null) {
            dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
        }
    }

    /** Forma "etiket: alan" satırı ekler ve alanı döndürür. */
    public <T extends Node> T add(String label, T field) {
        Label l = new Label(label);
        grid.add(l, 0, row);
        grid.add(field, 1, row);
        if (field instanceof javafx.scene.layout.Region r) {
            r.setMaxWidth(Double.MAX_VALUE);
        }
        row++;
        return field;
    }

    /** Formun altına açıklama satırı ekler. */
    public void addNote(String text) {
        Label note = new Label(text);
        note.getStyleClass().add("muted");
        note.setWrapText(true);
        grid.add(note, 0, row++, 2, 1);
    }

    /**
     * Pencereyi gösterir. Kaydet'e basılınca {@code save} çalışır; hata olursa pencere açık kalır.
     *
     * @return kayıt başarıyla yapıldıysa true
     */
    public boolean showAndSave(UiTasks.ThrowingRunnable save) {
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(SAVE);
        saveButton.getStyleClass().add("primary-button");
        saveButton.addEventFilter(ActionEvent.ACTION, e -> {
            try {
                // Kısa süren tek bir kayıt işlemi; hata olursa pencere açık kalsın diye senkron çalıştırılır.
                save.run();
            } catch (Exception ex) {
                Dialogs.error(ex);
                e.consume(); // Pencerenin kapanmasını engelle
            }
        });
        return dialog.showAndWait().filter(b -> b == SAVE).isPresent();
    }

    /** Klavyeyle yazılabilen tam sayı alanı; yazılan değer odak kaybında da kaydedilir. */
    public static Spinner<Integer> intSpinner(int min, int max, int initial) {
        Spinner<Integer> spinner = new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(min, max, initial));
        spinner.setEditable(true);
        spinner.getEditor().focusedProperty().addListener((obs, was, focused) -> {
            if (!focused) commit(spinner);
        });
        return spinner;
    }

    /** Spinner'ın metin kutusundaki değeri sayıya çevirip uygular (geçersizse eski değere döner). */
    public static int value(Spinner<Integer> spinner) {
        commit(spinner);
        return spinner.getValue();
    }

    private static void commit(Spinner<Integer> spinner) {
        String text = spinner.getEditor().getText();
        try {
            int v = Integer.parseInt(text.trim());
            SpinnerValueFactory.IntegerSpinnerValueFactory f =
                    (SpinnerValueFactory.IntegerSpinnerValueFactory) spinner.getValueFactory();
            f.setValue(Math.max(f.getMin(), Math.min(f.getMax(), v)));
        } catch (NumberFormatException e) {
            // Geçersiz giriş: eski değeri geri yaz
        }
        spinner.getEditor().setText(String.valueOf(spinner.getValue()));
    }
}
