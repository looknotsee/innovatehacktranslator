package com.team.translator;

import java.awt.image.BufferedImage;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

public class App extends Application {

    private Label status;
    private ComboBox<String> ocrLanguageCombo;      
    private ComboBox<String> targetLanguageCombo;  
    private Button btnTranslateLast;

    private String lastOcrText = null;
    private String lastOcrLangCode = null;

    private TextArea originalArea;
    private TextArea translatedArea;

    @Override
    public void start(Stage stage) {
        Label title = new Label("Auto-Translator");
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        status = new Label("Status: Ready");

        // ocr lang tesseract
        ocrLanguageCombo = new ComboBox<>();
        ocrLanguageCombo.getItems().addAll(
                "English (eng)",
                "Spanish (spa)",
                "Japanese (jpn)",
                "Eng + Spanish (eng+spa)",
                "Eng + Japanese (eng+jpn)"
        );
        ocrLanguageCombo.getSelectionModel().selectFirst();
        Label ocrLangLabel = new Label("OCR language:");

        // target lang translate
        targetLanguageCombo = new ComboBox<>();
        targetLanguageCombo.getItems().addAll(
                "English (en)",
                "Spanish (es)",
                "Japanese (ja)",
                "Chinese (zh)",
                "French (fr)"
        );
        targetLanguageCombo.getSelectionModel().selectFirst();
        Label targetLangLabel = new Label("Translate to:");

        //buttons
        Button btnDragOcr = new Button("Drag-to-Scan (OCR)");
        btnTranslateLast = new Button("Translate last OCR result");
        btnTranslateLast.setDisable(true);

        btnDragOcr.setOnAction(e -> startDragToScan(stage));
        btnTranslateLast.setOnAction(e -> translateLastResult(stage));

        HBox ocrRow = new HBox(8, ocrLangLabel, ocrLanguageCombo);
        HBox targetRow = new HBox(8, targetLangLabel, targetLanguageCombo);
        HBox buttonRow = new HBox(10, btnDragOcr, btnTranslateLast);
        originalArea = new TextArea();
        originalArea.setPromptText("Source text will appear here…");
        originalArea.setWrapText(true);
        originalArea.setEditable(false);

        translatedArea = new TextArea();
        translatedArea.setPromptText("Translated text will appear here…");
        translatedArea.setWrapText(true);
        translatedArea.setEditable(false);

        VBox root = new VBox(12,
            title,
            ocrRow,
            targetRow,
            buttonRow,
            new Label("Source:"),
            originalArea,
            new Label("Translated:"),
            translatedArea,
            status
    );
        root.setPadding(new Insets(14));
        root.setPrefSize(720, 220);

        stage.setTitle("Auto-Translator");

Scene scene = new Scene(root);


KeyCombination dragShortcut = new KeyCodeCombination(
        KeyCode.X,
        KeyCombination.CONTROL_DOWN
);

scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
    if (dragShortcut.match(event)) {
        startDragToScan(stage);   
        event.consume();
    }
});

stage.setScene(scene);
stage.setAlwaysOnTop(true);
stage.show();
    }

    // ---------- DRAG-TO-SCAN FLOW ----------
    private void startDragToScan(Stage owner) {
        Overlay overlay = new Overlay(new Stage(), new Overlay.OnSelect() {
            @Override
            public void onRectSelected(int x, int y, int w, int h) {
                status.setText("Status: Capturing...");

                new Thread(() -> {
                    try {
                        BufferedImage raw = Screencapture.capture(x, y, w, h);

                        String ocrLangCode = extractCodeFromParentheses(
                                ocrLanguageCombo.getSelectionModel().getSelectedItem(),
                                "eng"
                        );

                        String text = runOcrPipeline(raw, ocrLangCode);

                        Platform.runLater(() -> {
                            if (text == null || text.trim().isEmpty()) {
                                status.setText("Status: No text detected");
                                lastOcrText = null;
                                lastOcrLangCode = null;
                                btnTranslateLast.setDisable(true);

                                // clear the text areas in the main window
                                if (originalArea != null) originalArea.clear();
                                if (translatedArea != null) translatedArea.clear();

                                //info
                                Alert diagAlert = new Alert(Alert.AlertType.INFORMATION);
                                diagAlert.setTitle("OCR Result");
                                diagAlert.setHeaderText("No text detected");
                                diagAlert.setContentText(
                                        "The selected region did not yield readable text.\n\n" +
                                        "Try a clearer region, zoom in the text, or pick a different OCR language."
                                );
                                diagAlert.initOwner(owner);
                                diagAlert.initModality(Modality.APPLICATION_MODAL);
                                diagAlert.show();

                            } else {
                                status.setText("Status: OCR complete");
                                lastOcrText = text;
                                lastOcrLangCode = ocrLangCode;
                                btnTranslateLast.setDisable(false);
                                if (originalArea != null) {
                                    originalArea.setText(text);
                                }
                                translateLastResult(owner);
                            }
                        });


                    } catch (Exception ex) {
                        ex.printStackTrace();
                        Platform.runLater(() -> {
                            status.setText("Status: OCR error");
                            Alert err = new Alert(Alert.AlertType.ERROR);
                            err.setTitle("OCR Error");
                            err.setHeaderText("Error during OCR");
                            err.setContentText(
                                    "Message: " + ex.getMessage() + "\n\n" +
                                            "Check that Tesseract is installed and that tessdata + language packs exist."
                            );
                            err.initOwner(owner);
                            err.initModality(Modality.APPLICATION_MODAL);
                            err.show();
                        });
                    }
                }).start();
            }

            @Override
            public void onCanceled() {
                Platform.runLater(() -> status.setText("Status: Canceled"));
            }
        });

        overlay.show();
    }


    //translationflow
    private void translateLastResult(Stage owner) {
    if (lastOcrText == null || lastOcrText.trim().isEmpty()) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle("No OCR Text");
        a.setHeaderText("Nothing to translate");
        a.setContentText("Scan some text first using Drag-to-Scan.");
        a.initOwner(owner);
        a.initModality(Modality.APPLICATION_MODAL);
        a.show();
        return;
    }

    String targetCode = extractCodeFromParentheses(
            targetLanguageCombo.getSelectionModel().getSelectedItem(),
            "en"
    );

    String sourceCode = mapOcrToTranslatorCode(lastOcrLangCode);

    status.setText("Status: Translating...");

    new Thread(() -> {
        try {
            TranslatorService translator = new TranslatorService("http://127.0.0.1:5000/translate");
            String translated = translator.translate(lastOcrText, sourceCode, targetCode);

            Platform.runLater(() -> {
                status.setText("Status: Translation complete");
                if (originalArea != null) {
                    originalArea.setText(lastOcrText);
                }
                if (translatedArea != null) {
                    translatedArea.setText(translated);
                }
            });

        } catch (Exception ex) {
            ex.printStackTrace();
            Platform.runLater(() -> {
                status.setText("Status: Translation error");
                if (translatedArea != null) {
                    translatedArea.clear();
                }

                Alert err = new Alert(Alert.AlertType.ERROR);
                err.setTitle("Translation Error");
                err.setHeaderText("Error during translation");
                err.setContentText("Message: " + ex.getMessage());
                err.initOwner(owner);
                err.initModality(Modality.APPLICATION_MODAL);
                err.show();
            });
        }
    }).start();
}
    

    //ocr
    private String runOcrPipeline(BufferedImage raw, String langCode) throws Exception {
        OcrService ocr = new OcrService("C:\\Program Files\\Tesseract-OCR", langCode);

        //scale 2x first
        BufferedImage scaledRaw = ImagePrep.scale2x(raw);
        String text = safeRead(ocr, scaledRaw);
        if (hasText(text)) {
            return text;
        }

        // add high-contrast
        BufferedImage highContrast = ImagePrep.toHighContrast(raw, 0); // auto-threshold
        BufferedImage scaledHigh = ImagePrep.scale2x(highContrast);
        text = safeRead(ocr, scaledHigh);

        return text;
    }

    private boolean hasText(String text) {
        return text != null && !text.trim().isEmpty();
    }

    private String safeRead(OcrService ocr, BufferedImage image) {
        try {
            return ocr.read(image);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private String extractCodeFromParentheses(String displayText, String defaultCode) {
        if (displayText == null) return defaultCode;
        int open = displayText.indexOf('(');
        int close = displayText.indexOf(')');
        if (open >= 0 && close > open) {
            return displayText.substring(open + 1, close).trim();
        }
        return defaultCode;
    }

    private String mapOcrToTranslatorCode(String ocrLang) {
    if (ocrLang == null) return "auto";

    switch (ocrLang) {          
        case "eng":
            return "en";
        case "spa":
            return "es";
        case "jpn":
            return "ja";
        default:
            return "auto";
    }
}
    public static void main(String[] args) {
        launch();
    }
}