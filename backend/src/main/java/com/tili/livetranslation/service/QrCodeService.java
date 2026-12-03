package com.tili.livetranslation.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

@ApplicationScoped
public class QrCodeService {

    /** Public URL of the Vue frontend, e.g. https://zana.example.edu */
    @ConfigProperty(name = "zana.public-base-url", defaultValue = "http://localhost:5000")
    String publicBaseUrl;

    /** The Vue app uses hash routing: /#/student/join/{code} */
    public String buildJoinUrl(String joinCode, String baseUrlOverride) {
        String base = baseUrlOverride != null && baseUrlOverride.matches("^https?://[^\\s]+$")
                ? baseUrlOverride : publicBaseUrl;
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        return base + "/#/student/join/" + joinCode;
    }

    public byte[] generateQrPng(String url, int size) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, size, size,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 2));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("Failed to generate QR code", e);
        }
    }
}
