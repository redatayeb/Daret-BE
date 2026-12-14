package org.exemple.daretbe.storage;

import java.nio.file.Path;
import java.util.Set;
import org.exemple.daretbe.exception.InvalidRequestException;
import org.springframework.stereotype.Component;

@Component
public class ProofContentTypeDetector {

    public static final Set<String> ALLOWED_TYPES =
            Set.of("image/jpeg", "image/png", "image/webp", "application/pdf");

    public DetectedFileType detect(byte[] bytes) {
        if (bytes == null || bytes.length < 4) {
            throw new InvalidRequestException("Unsupported or empty proof file");
        }

        // JPEG: FF D8 FF
        if (bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8 && bytes[2] == (byte) 0xFF) {
            return new DetectedFileType("image/jpeg", ".jpg");
        }

        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (bytes.length >= 8
                && bytes[0] == (byte) 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            return new DetectedFileType("image/png", ".png");
        }

        // WEBP: "RIFF" .... "WEBP"
        if (bytes.length >= 12
                && bytes[0] == 'R'
                && bytes[1] == 'I'
                && bytes[2] == 'F'
                && bytes[3] == 'F'
                && bytes[8] == 'W'
                && bytes[9] == 'E'
                && bytes[10] == 'B'
                && bytes[11] == 'P') {
            return new DetectedFileType("image/webp", ".webp");
        }

        // PDF: "%PDF-"
        if (bytes.length >= 5
                && bytes[0] == '%'
                && bytes[1] == 'P'
                && bytes[2] == 'D'
                && bytes[3] == 'F'
                && bytes[4] == '-') {
            return new DetectedFileType("application/pdf", ".pdf");
        }

        throw new InvalidRequestException(
                "Unsupported file format. Allowed types: JPEG, PNG, WEBP, PDF");
    }

    public String sanitizeFilename(String rawFilename, String fallbackExtension) {
        if (rawFilename == null || rawFilename.isBlank()) {
            return "proof" + fallbackExtension;
        }
        String baseName = Path.of(rawFilename).getFileName().toString();
        String cleaned = baseName.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        if (cleaned.isEmpty() || cleaned.equals(".") || cleaned.equals("..")) {
            return "proof" + fallbackExtension;
        }
        return cleaned.length() > 200 ? cleaned.substring(0, 200) : cleaned;
    }

    public record DetectedFileType(String contentType, String extension) {}
}
