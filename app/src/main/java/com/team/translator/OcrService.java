package com.team.translator;

import java.awt.image.BufferedImage;
import java.io.File;

import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;

public class OcrService {

    private final Tesseract tesseract;
    private final String language;
    private final String tessdataPath;

    public OcrService(String tesseractInstallPath, String languageCode) throws Exception {
        if (languageCode == null || languageCode.trim().isEmpty()) {
            throw new IllegalArgumentException("languageCode must not be empty.");
        }

        this.language = languageCode.trim();

        File base = new File(tesseractInstallPath);
        File tessdataDir = new File(base, "tessdata");
        if (!tessdataDir.exists()) {
            tessdataDir = base;
        }
        this.tessdataPath = tessdataDir.getAbsolutePath();

        this.tesseract = new Tesseract();
        this.tesseract.setDatapath(this.tessdataPath);
        this.tesseract.setLanguage(this.language);

        this.tesseract.setOcrEngineMode(1); 
        this.tesseract.setPageSegMode(6);   
        this.tesseract.setTessVariable("user_defined_dpi", "300");
    }

    public String read(BufferedImage image) throws Exception {
        try {
            return tesseract.doOCR(image);
        } catch (TesseractException e) {
            throw new Exception("OCR failed: " + e.getMessage(), e);
        } catch (Throwable t) {
            throw new Exception("Unexpected OCR error: " + t.getMessage(), t);
        }
    }

    public String getLanguage() {
        return language;
    }

    public String getTessdataPath() {
        return tessdataPath;
    }
}