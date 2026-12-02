package webattendance.justification.application;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.apache.pdfbox.Loader;
import org.springframework.stereotype.Component;

import webattendance.policy.domain.LaborPolicies;

@Component
public class DocumentValidator {
    public record Document(String name, String contentType, byte[] bytes) {}

    private static final long MAX_IMAGE_PIXELS = 25_000_000;

    public Document validate(String originalName, byte[] bytes) {
        if (bytes.length == 0 || bytes.length > LaborPolicies.MAX_DOCUMENT_BYTES) {
            throw new IllegalArgumentException("Adjunta un archivo no vacío de hasta 5 MB.");
        }
        String name = originalName == null ? "" : originalName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        int dot = name.lastIndexOf('.');
        String extension = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        String contentType = switch (extension) {
            case "pdf" -> validatePdf(bytes);
            case "jpg", "jpeg" -> validateImage(bytes, "JPEG", "image/jpeg");
            case "png" -> validateImage(bytes, "PNG", "image/png");
            default -> throw invalid();
        };
        String stem = name.substring(0, dot).replaceAll("[^\\p{L}\\p{N} ._-]", "_").strip();
        if (stem.isBlank()) stem = "justificacion";
        int end = stem.offsetByCodePoints(0, Math.min(stem.codePointCount(0, stem.length()), 100));
        return new Document(stem.substring(0, end) + "." + extension, contentType, bytes);
    }

    private static String validatePdf(byte[] bytes) {
        if (bytes.length < 8 || bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D' ||
                bytes[3] != 'F' || bytes[4] != '-') {
            throw invalid();
        }
        try (var pdf = Loader.loadPDF(bytes)) {
            if (pdf.isEncrypted() || pdf.getNumberOfPages() == 0) throw invalid();
            return "application/pdf";
        } catch (IOException e) {
            throw invalid();
        }
    }

    private static String validateImage(byte[] bytes, String format, String mediaType) {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalid();
            var reader = readers.next();
            try {
                if (!reader.getFormatName().equalsIgnoreCase(format)) throw invalid();
                reader.setInput(input, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_IMAGE_PIXELS) {
                    throw new IllegalArgumentException("La imagen debe tener hasta 25 megapíxeles.");
                }
                var warned = new AtomicBoolean();
                reader.addIIOReadWarningListener((source, warning) -> warned.set(true));
                var parameters = reader.getDefaultReadParam();
                parameters.setSourceSubsampling(4, 4, 0, 0);
                if (reader.read(0, parameters) == null || warned.get()) throw invalid();
                return mediaType;
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw invalid();
        }
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("El documento debe ser un PDF, JPG o PNG válido y coincidir con su extensión.");
    }
}
