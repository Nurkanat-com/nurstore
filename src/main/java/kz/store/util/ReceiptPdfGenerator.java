package kz.store.util;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Генератор PDF-чеков (формат PDF 1.4) для заказов NurStore. */
public final class ReceiptPdfGenerator {
    private static final Map<Character, String> TRANSLIT = Map.ofEntries(
            Map.entry('а', "a"), Map.entry('б', "b"), Map.entry('в', "v"), Map.entry('г', "g"),
            Map.entry('д', "d"), Map.entry('е', "e"), Map.entry('ё', "yo"), Map.entry('ж', "zh"),
            Map.entry('з', "z"), Map.entry('и', "i"), Map.entry('й', "y"), Map.entry('к', "k"),
            Map.entry('л', "l"), Map.entry('м', "m"), Map.entry('н', "n"), Map.entry('о', "o"),
            Map.entry('п', "p"), Map.entry('р', "r"), Map.entry('с', "s"), Map.entry('т', "t"),
            Map.entry('у', "u"), Map.entry('ф', "f"), Map.entry('х', "kh"), Map.entry('ц', "ts"),
            Map.entry('ч', "ch"), Map.entry('ш', "sh"), Map.entry('щ', "shch"), Map.entry('ъ', ""),
            Map.entry('ы', "y"), Map.entry('ь', ""), Map.entry('э', "e"), Map.entry('ю', "yu"),
            Map.entry('я', "ya"), Map.entry('ә', "a"), Map.entry('ғ', "gh"), Map.entry('қ', "q"),
            Map.entry('ң', "ng"), Map.entry('ө', "o"), Map.entry('ұ', "u"), Map.entry('ү', "u"),
            Map.entry('һ', "h"), Map.entry('і', "i"), Map.entry('₸', " KZT")
    );

    private ReceiptPdfGenerator() {}

    public static byte[] generate(long orderId, String username, String email,
                                  String gameTitle, long amount, String method,
                                  String status, String createdAt) {
        String payLabel = "card".equalsIgnoreCase(method) ? "Bank Card" : "NurStore Wallet";
        String stLabel = "PAID".equalsIgnoreCase(status) ? "PAID (CONFIRMED)" : "REFUNDED";

        StringBuilder stream = new StringBuilder();
        // Рамка чека
        stream.append("0.15 0.25 0.35 RG 1.5 w 40 430 515 370 re S\n");
        stream.append("0.10 0.16 0.22 rg 40 745 515 55 re f\n");

        // Шапка
        stream.append("1 1 1 rg\n");
        text(stream, 60, 773, "F2", 18, "NURSTORE DIGITAL RECEIPT");
        text(stream, 60, 755, "F1", 10, "Official Electronic Payment Confirmation");

        // Тело чека
        stream.append("0.1 0.1 0.1 rg\n");
        text(stream, 60, 715, "F2", 12, "Receipt / Order No:  #" + orderId);
        text(stream, 60, 695, "F1", 11, "Date (UTC):          " + safeAscii(createdAt));
        text(stream, 60, 675, "F1", 11, "Customer Login:      " + safeAscii(username));
        text(stream, 60, 655, "F1", 11, "Customer Email:      " + safeAscii(email));

        stream.append("0.75 0.75 0.75 RG 0.8 w 60 638 m 535 638 l S\n");

        text(stream, 60, 615, "F2", 12, "Purchased Product:");
        text(stream, 60, 595, "F1", 12, safeAscii(gameTitle));

        stream.append("0.75 0.75 0.75 RG 0.8 w 60 578 m 535 578 l S\n");

        text(stream, 60, 555, "F1", 11, "Payment Method:      " + payLabel);
        text(stream, 60, 535, "F1", 11, "Order Status:        " + stLabel);
        text(stream, 60, 505, "F2", 14, "TOTAL AMOUNT:        " + amount + " KZT");

        // Печать статуса
        if ("PAID".equalsIgnoreCase(status)) {
            stream.append("0.13 0.55 0.23 RG 1.5 w 400 495 130 32 re S\n");
            stream.append("0.13 0.55 0.23 rg\n");
            text(stream, 422, 506, "F2", 12, "VERIFIED PAID");
        } else {
            stream.append("0.75 0.20 0.20 RG 1.5 w 400 495 130 32 re S\n");
            stream.append("0.75 0.20 0.20 rg\n");
            text(stream, 430, 506, "F2", 12, "REFUNDED");
        }

        stream.append("0.45 0.45 0.45 rg\n");
        text(stream, 60, 452, "F1", 9, "Thank you for choosing NurStore! Keep this receipt for warranty and refund support.");

        return buildPdfDocument(stream.toString().getBytes(StandardCharsets.ISO_8859_1));
    }

    private static void text(StringBuilder sb, int x, int y, String font, int size, String value) {
        String escaped = value.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
        sb.append("BT /").append(font).append(' ').append(size).append(" Tf ")
                .append(x).append(' ').append(y).append(" Td (").append(escaped).append(") Tj ET\n");
    }

    private static String safeAscii(String input) {
        if (input == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            char lower = Character.toLowerCase(ch);
            if (TRANSLIT.containsKey(lower)) {
                String tr = TRANSLIT.get(lower);
                if (!tr.isEmpty() && Character.isUpperCase(ch)) {
                    tr = Character.toUpperCase(tr.charAt(0)) + tr.substring(1);
                }
                out.append(tr);
            } else if (ch >= 32 && ch <= 126) {
                out.append(ch);
            } else {
                out.append(' ');
            }
        }
        return out.toString();
    }

    private static byte[] buildPdfDocument(byte[] contentStream) {
        try {
            ByteArrayOutputStream pdf = new ByteArrayOutputStream();
            List<Integer> offsets = new ArrayList<>();
            pdf.write("%PDF-1.4\n".getBytes(StandardCharsets.ISO_8859_1));

            offsets.add(pdf.size());
            pdf.write("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n".getBytes(StandardCharsets.ISO_8859_1));

            offsets.add(pdf.size());
            pdf.write("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n".getBytes(StandardCharsets.ISO_8859_1));

            offsets.add(pdf.size());
            pdf.write(("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] " +
                    "/Contents 4 0 R /Resources << /Font << /F1 5 0 R /F2 6 0 R >> >> >>\nendobj\n")
                    .getBytes(StandardCharsets.ISO_8859_1));

            offsets.add(pdf.size());
            pdf.write(("4 0 obj\n<< /Length " + contentStream.length + " >>\nstream\n").getBytes(StandardCharsets.ISO_8859_1));
            pdf.write(contentStream);
            pdf.write("\nendstream\nendobj\n".getBytes(StandardCharsets.ISO_8859_1));

            offsets.add(pdf.size());
            pdf.write("5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n".getBytes(StandardCharsets.ISO_8859_1));

            offsets.add(pdf.size());
            pdf.write("6 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>\nendobj\n".getBytes(StandardCharsets.ISO_8859_1));

            int xrefOffset = pdf.size();
            pdf.write(("xref\n0 " + (offsets.size() + 1) + "\n").getBytes(StandardCharsets.ISO_8859_1));
            pdf.write("0000000000 65535 f \n".getBytes(StandardCharsets.ISO_8859_1));
            for (int off : offsets) {
                pdf.write(String.format("%010d 00000 n \n", off).getBytes(StandardCharsets.ISO_8859_1));
            }
            pdf.write(("trailer\n<< /Size " + (offsets.size() + 1) + " /Root 1 0 R >>\nstartxref\n" + xrefOffset + "\n%%EOF")
                    .getBytes(StandardCharsets.ISO_8859_1));
            return pdf.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Ошибка генерации PDF-чека", e);
        }
    }
}