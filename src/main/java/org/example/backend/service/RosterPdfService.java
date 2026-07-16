package org.example.backend.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import org.example.backend.dto.EventDtos;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Locale;

@Service
public class RosterPdfService {

    private static final Color ACCENT  = new Color(255, 107, 53);
    private static final Color MUTED   = new Color(120, 120, 120);
    private static final Color ROW_ALT = new Color(245, 245, 245);
    private static final Color BORDER  = new Color(230, 230, 230);

    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                    .withLocale(Locale.getDefault())
                    .withZone(ZoneId.systemDefault());

    // ── Accessors used from EventView (assumed a record) ────────────────────
    //   ev.title(), ev.sport(), ev.level(), ev.locationName(), ev.address(),
    //   ev.latitude(), ev.longitude(), ev.startsAt() [Instant], ev.capacity(),
    //   ev.creatorName(), ev.participants() -> List<Participant>(userId(), name())
    // If EventView is a class with getters, swap .title() -> .getTitle() etc.
    public byte[] build(EventDtos.EventView ev) {
        Document doc = new Document(PageSize.A4, 48, 48, 48, 48);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();

            doc.add(new Paragraph(ev.title(),
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 22, Color.BLACK)));

            String sub = notBlank(ev.level())
                    ? ev.sport() + "   \u00b7   " + ev.level()
                    : ev.sport();
            Paragraph subPara = new Paragraph(sub, FontFactory.getFont(FontFactory.HELVETICA, 12, MUTED));
            subPara.setSpacingAfter(16);
            doc.add(subPara);

            Font lf = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.BLACK);
            Font vf = FontFactory.getFont(FontFactory.HELVETICA, 11, Color.BLACK);

            List<EventDtos.Participant> people = ev.participants() != null ? ev.participants() : List.of();

            addDetail(doc, lf, vf, "When", WHEN.format(ev.startsAt()));
            addDetail(doc, lf, vf, "Location", firstNonBlank(ev.locationName(), ev.address(), "\u2014"));
            if (notBlank(ev.address()) && notBlank(ev.locationName()))
                addDetail(doc, lf, vf, "Address", ev.address());
            if (ev.latitude() != null && ev.longitude() != null)
                addDetail(doc, lf, vf, "Coordinates",
                        String.format(Locale.US, "%.5f, %.5f", ev.latitude(), ev.longitude()));
            addDetail(doc, lf, vf, "Going",
                    ev.capacity() != null ? people.size() + " / " + ev.capacity()
                            : people.size() + " (no limit)");
            addDetail(doc, lf, vf, "Organizer", ev.creatorName());

            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(new float[]{1f, 5f, 3f});
            table.setWidthPercentage(100);
            table.setSpacingBefore(8);
            addHeaderCell(table, "#");
            addHeaderCell(table, "Name");
            addHeaderCell(table, "User ID");

            if (people.isEmpty()) {
                PdfPCell empty = new PdfPCell(new Phrase("No one has joined yet.",
                        FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 10, MUTED)));
                empty.setColspan(3);
                empty.setPadding(8);
                empty.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(empty);
            } else {
                Font cf = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
                for (int i = 0; i < people.size(); i++) {
                    EventDtos.Participant p = people.get(i);
                    Color bg = (i % 2 == 1) ? ROW_ALT : Color.WHITE;
                    table.addCell(bodyCell(String.valueOf(i + 1), cf, bg));
                    table.addCell(bodyCell(p.name(), cf, bg));
                    table.addCell(bodyCell(String.valueOf(p.userId()), cf, bg));
                }
            }
            doc.add(table);

            Paragraph foot = new Paragraph(
                    "Generated " + WHEN.format(Instant.now()) + "  \u00b7  ActiveConnect",
                    FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(150, 150, 150)));
            foot.setSpacingBefore(18);
            doc.add(foot);

            doc.close();
            return out.toByteArray();
        } catch (DocumentException e) {
            doc.close();
            throw new RuntimeException("Failed to build roster PDF", e);
        }
    }

    private void addDetail(Document doc, Font lf, Font vf, String k, String v) throws DocumentException {
        Paragraph p = new Paragraph();
        p.add(new Chunk(k + ":  ", lf));
        p.add(new Chunk(v, vf));
        p.setSpacingAfter(3);
        doc.add(p);
    }

    private void addHeaderCell(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text,
                FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE)));
        cell.setBackgroundColor(ACCENT);
        cell.setPadding(6);
        cell.setBorderColor(Color.WHITE);
        table.addCell(cell);
    }

    private PdfPCell bodyCell(String text, Font font, Color bg) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(bg);
        cell.setPadding(6);
        cell.setBorderColor(BORDER);
        return cell;
    }

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (notBlank(v)) return v;
        return "";
    }
}