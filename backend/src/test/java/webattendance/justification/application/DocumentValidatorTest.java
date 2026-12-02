package webattendance.justification.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import javax.imageio.ImageIO;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;

import webattendance.policy.domain.LaborPolicies;

class DocumentValidatorTest {
    private final DocumentValidator validator = new DocumentValidator();

    @Test
    void parsesSupportedDocumentFormatsAndRejectsMismatches() throws IOException {
        try (var pdf = new PDDocument(); var bytes = new ByteArrayOutputStream()) {
            pdf.addPage(new PDPage());
            pdf.save(bytes);
            assertEquals("application/pdf", validator.validate("constancia.pdf", bytes.toByteArray()).contentType());
        }
        var png = image("PNG");
        assertEquals("image/png", validator.validate("carpeta/constancia.png", png).contentType());
        assertEquals("image/jpeg", validator.validate("constancia.JPG", image("JPEG")).contentType());
        assertThrows(IllegalArgumentException.class, () -> validator.validate("falso.jpg", png));
        assertThrows(IllegalArgumentException.class, () -> validator.validate("falso.pdf",
                "%PDF-1.7 no es un documento".getBytes(StandardCharsets.UTF_8)));
        assertThrows(IllegalArgumentException.class, () -> validator.validate("grande.png",
                new byte[LaborPolicies.MAX_DOCUMENT_BYTES + 1]));
    }

    @Test
    void deadlineCountsThreeWorkdaysAfterTheIncident() {
        assertEquals(LocalDate.of(2026, 12, 9), LaborPolicies.justificationDeadline(LocalDate.of(2026, 12, 4)));
    }

    private byte[] image(String format) throws IOException {
        try (var out = new ByteArrayOutputStream()) {
            ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), format, out);
            return out.toByteArray();
        }
    }
}
