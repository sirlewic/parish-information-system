package com.parish.parishis.service;

import com.lowagie.text.Document;
import com.lowagie.text.Image;
import com.lowagie.text.DocumentException;
import com.lowagie.text.PageSize;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfImportedPage;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfWriter;
import com.parish.parishis.domain.enums.CertificateType;
import org.springframework.core.io.ClassPathResource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Makes the PDF that is printed onto the parish's pre-printed certificate stationery.
 * It prints TEXT ONLY, no borders or logos, at fixed positions on a plain A4 page.
 * <p>
 * PORTRAIT or LANDSCAPE: set parish.certificate.orientation (application.properties) to match the stationery.
 * The default is portrait. Every certificate uses the same orientation.
 * <p>
 * TO ADJUST ALIGNMENT: change the numbers in PORTRAIT or LANDSCAPE below. Each line is
 * field name -> (x in mm from the left, y in mm from the top, font size, bold?, centred?)
 * Print one test page on plain paper, hold it against the stationery in front of a window, and nudge the numbers.
 */
@Service
public class CertificatePdfService {

    /**
     * A place on the page. If centred, x is the middle of the text instead of its start.
     */
    record Spot(double x, double y, float size, Face face, boolean centred) {
    }

    /** SCRIPT is for the name (Pinyon Script), the others are Crimson Pro. All three are embedded, OFL licence. */
    enum Face { SCRIPT, BODY, ITALIC, BOLD }

    private static final Map<CertificateType, Map<String, Spot>> PORTRAIT = new LinkedHashMap<>();
    private static final Map<CertificateType, Map<String, Spot>> LANDSCAPE = new LinkedHashMap<>();

    @Value("${parish.certificate.orientation:portrait}")
    private String orientation = "portrait";

    private boolean landscape() {
        return "landscape".equalsIgnoreCase(orientation == null ? "" : orientation.trim());
    }

    static {
        Map<String, Spot> b = new LinkedHashMap<>();
        b.put("certificateNo", new Spot(150, 30, 10, Face.BODY, false));
        b.put("parish", new Spot(105, 62, 15, Face.BOLD, true));
        b.put("fullName", new Spot(105, 100, 28, Face.SCRIPT, true));
        b.put("dateOfBirth", new Spot(105, 118, 15, Face.BODY, true));
        b.put("baptismDate", new Spot(105, 134, 15, Face.BODY, true));
        b.put("parents", new Spot(105, 150, 15, Face.BODY, true));
        b.put("godparents", new Spot(105, 166, 15, Face.BODY, true));
        b.put("minister", new Spot(105, 182, 15, Face.BODY, true));
        b.put("registerNo", new Spot(40, 250, 10, Face.BODY, false));
        b.put("issueDate", new Spot(150, 250, 10, Face.BODY, false));
        PORTRAIT.put(CertificateType.BAPTISM, b);

        Map<String, Spot> c = new LinkedHashMap<>();
        c.put("certificateNo", new Spot(150, 30, 10, Face.BODY, false));
        c.put("parish", new Spot(105, 62, 15, Face.BOLD, true));
        c.put("fullName", new Spot(105, 100, 28, Face.SCRIPT, true));
        c.put("dateOfBirth", new Spot(105, 118, 15, Face.BODY, true));
        c.put("baptismDetails", new Spot(105, 134, 15, Face.BODY, true));
        c.put("confirmationDate", new Spot(105, 150, 15, Face.BODY, true));
        c.put("bishop", new Spot(105, 166, 15, Face.BODY, true));
        c.put("registerNo", new Spot(40, 250, 10, Face.BODY, false));
        c.put("issueDate", new Spot(150, 250, 10, Face.BODY, false));
        PORTRAIT.put(CertificateType.CONFIRMATION, c);

        // A4 landscape is 297 x 210 mm; the middle of the page is x = 148.5
        Map<String, Spot> lb = new LinkedHashMap<>();
        lb.put("certificateNo", new Spot(234, 24, 10, Face.BODY, false));
        lb.put("parish", new Spot(148.5, 49, 15, Face.BOLD, true));
        lb.put("fullName", new Spot(148.5, 76, 28, Face.SCRIPT, true));
        lb.put("dateOfBirth", new Spot(148.5, 90, 15, Face.BODY, true));
        lb.put("baptismDate", new Spot(148.5, 101.5, 15, Face.BODY, true));
        lb.put("parents", new Spot(148.5, 113, 15, Face.BODY, true));
        lb.put("godparents", new Spot(148.5, 124.5, 15, Face.BODY, true));
        lb.put("minister", new Spot(148.5, 136, 15, Face.BODY, true));
        lb.put("registerNo", new Spot(45, 191, 10, Face.BODY, false));
        lb.put("issueDate", new Spot(234, 191, 10, Face.BODY, false));
        LANDSCAPE.put(CertificateType.BAPTISM, lb);

        Map<String, Spot> lc = new LinkedHashMap<>();
        lc.put("certificateNo", new Spot(234, 24, 10, Face.BODY, false));
        lc.put("parish", new Spot(148.5, 49, 15, Face.BOLD, true));
        lc.put("fullName", new Spot(148.5, 76, 28, Face.SCRIPT, true));
        lc.put("dateOfBirth", new Spot(148.5, 90, 15, Face.BODY, true));
        lc.put("baptismDetails", new Spot(148.5, 101.5, 15, Face.BODY, true));
        lc.put("confirmationDate", new Spot(148.5, 113, 15, Face.BODY, true));
        lc.put("bishop", new Spot(148.5, 124.5, 15, Face.BODY, true));
        lc.put("registerNo", new Spot(45, 191, 10, Face.BODY, false));
        lc.put("issueDate", new Spot(234, 191, 10, Face.BODY, false));
        LANDSCAPE.put(CertificateType.CONFIRMATION, lc);
    }

    private static final float MM = 72f / 25.4f;
    private static final String[] FONT_FILES = {"PinyonScript.ttf", "CrimsonPro-Medium.ttf",
            "CrimsonPro-MediumItalic.ttf", "CrimsonPro-SemiBold.ttf"};

    private static byte[] fontBytes(String file) throws IOException {
        try (InputStream in = new ClassPathResource("certificate-fonts/" + file).getInputStream()) {
            return in.readAllBytes();
        }
    }

    private static BaseFont embedded(String file) throws DocumentException, IOException {
        return BaseFont.createFont(file, BaseFont.WINANSI, BaseFont.EMBEDDED, true, fontBytes(file), null);
    }

    /**
     * values: field name (as in the layout maps) to the text to print. Fields with no value are skipped.
     * templateBytes: the approved template file (PDF, PNG or JPG). When given it is drawn first, full page, and the text is
     * printed on top of it. The page takes the template's size and orientation. When null, only the text is printed
     * (for pre-printed stationery) on a plain A4 page in the orientation set in application.properties.
     */
    public byte[] render(CertificateType type, Map<String, String> values, byte[] templateBytes, boolean templateIsPdf) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfReader reader = null;
        try {
            Rectangle page = landscape() ? PageSize.A4.rotate() : PageSize.A4;
            Image background = null;
            if (templateBytes != null) {
                if (templateIsPdf) {
                    reader = new PdfReader(templateBytes);
                    page = new Rectangle(reader.getPageSizeWithRotation(1));
                } else {
                    background = Image.getInstance(templateBytes);
                    page = background.getWidth() > background.getHeight() ? PageSize.A4.rotate() : PageSize.A4;
                }
            }
            boolean wide = page.getWidth() > page.getHeight();
            Map<String, Spot> layout = (wide ? LANDSCAPE : PORTRAIT).get(type);
            // the layout is in A4 millimetres; a template of another size is scaled
            float scale = page.getWidth() / (wide ? PageSize.A4.getHeight() : PageSize.A4.getWidth());

            Document doc = new Document(page, 0, 0, 0, 0);
            PdfWriter w = PdfWriter.getInstance(doc, out);
            doc.open();
            PdfContentByte cb = w.getDirectContent();
            if (reader != null) {
                PdfImportedPage tpl = w.getImportedPage(reader, 1);
                cb.addTemplate(tpl, 0, 0);
            } else if (background != null) {
                background.setAbsolutePosition(0, 0);
                background.scaleAbsolute(page.getWidth(), page.getHeight());
                cb.addImage(background);
            }
            BaseFont script = embedded(FONT_FILES[0]);
            BaseFont body = embedded(FONT_FILES[1]);
            BaseFont italic = embedded(FONT_FILES[2]);
            BaseFont bold = embedded(FONT_FILES[3]);
            float pageHeight = page.getHeight();
            for (Map.Entry<String, Spot> e : layout.entrySet()) {
                String text = values.get(e.getKey());
                if (text == null || text.isBlank()) continue;
                Spot s = e.getValue();
                BaseFont f = switch (s.face()) {
                    case SCRIPT -> script;
                    case ITALIC -> italic;
                    case BOLD -> bold;
                    default -> body;
                };
                cb.beginText();
                cb.setFontAndSize(f, s.size() * scale);
                cb.showTextAligned(s.centred() ? PdfContentByte.ALIGN_CENTER : PdfContentByte.ALIGN_LEFT,
                        text, (float) (s.x() * MM * scale), pageHeight - (float) (s.y() * MM * scale), 0);
                cb.endText();
            }
            doc.close();
        } catch (IOException | RuntimeException ex) {
            throw new ServiceException("The certificate PDF could not be made. Try again.");
        } finally {
            if (reader != null) reader.close();
        }
        return out.toByteArray();
    }

    public List<String> fieldsFor(CertificateType type) {
        return List.copyOf(PORTRAIT.get(type).keySet());
    }
}
