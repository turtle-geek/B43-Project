package b43;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public final class Out {
    private Out() {}

    public static String fmt(Object val) {
        if (val == null) {
            return "-";
        }
        if (val instanceof BigDecimal) {
            return ((BigDecimal) val).setScale(2, RoundingMode.HALF_UP).toPlainString();
        }
        if (val instanceof Double || val instanceof Float) {
            double d = ((Number) val).doubleValue();
            if (Double.isNaN(d)) {
                return "-";
            }
            if (Math.abs(d) >= 1000) {
                return String.format("%,.2f", d);
            }
            return String.format("%.4f", d);
        }
        if (val instanceof Timestamp) {
            String s = val.toString();
            int dot = s.indexOf('.');
            if (dot > 0) {
                return s.substring(0, dot);
            }
            return s;
        }
        return val.toString();
    }

    public static String money(double amount) {
        return String.format("$%,.2f", amount);
    }

    public static String money(BigDecimal amount) {
        if (amount == null) {
            return "-";
        }
        return money(amount.doubleValue());
    }

    public static void table(Db.Result result) {
        List<String[]> rows = new ArrayList<>();
        for (Object[] row : result.rows) {
            String[] cells = new String[row.length];
            for (int i = 0; i < row.length; i++) {
                cells[i] = fmt(row[i]);
            }
            rows.add(cells);
        }
        table(result.columns, rows);
    }

    public static void table(List<String> headers, List<String[]> rows) {
        if (rows.isEmpty()) {
            System.out.println("  (none)");
            return;
        }

        int numCols = headers.size();
        int[] widths = new int[numCols];
        for (int i = 0; i < numCols; i++) {
            widths[i] = headers.get(i).length();
        }
        for (String[] row : rows) {
            for (int i = 0; i < numCols; i++) {
                for (String part : row[i].split("\n")) {
                    widths[i] = Math.max(widths[i], Math.min(part.length(), 80));
                }
            }
        }

        StringBuilder sep = new StringBuilder("  +");
        for (int i = 0; i < numCols; i++) {
            sep.append(repeat('-', widths[i] + 2)).append('+');
        }

        System.out.println(sep);
        System.out.println(formatRow(headers.toArray(new String[0]), widths));
        System.out.println(sep);

        for (String[] row : rows) {
            List<List<String>> wrappedCells = new ArrayList<>();
            int maxLines = 1;
            for (int i = 0; i < numCols; i++) {
                List<String> lines = wrap(row[i], widths[i]);
                wrappedCells.add(lines);
                maxLines = Math.max(maxLines, lines.size());
            }

            for (int lineIdx = 0; lineIdx < maxLines; lineIdx++) {
                String[] lineCells = new String[numCols];
                for (int i = 0; i < numCols; i++) {
                    List<String> cellLines = wrappedCells.get(i);
                    lineCells[i] = lineIdx < cellLines.size() ? cellLines.get(lineIdx) : "";
                }
                System.out.println(formatRow(lineCells, widths));
            }
        }
        System.out.println(sep);
    }

    private static List<String> wrap(String text, int width) {
        List<String> lines = new ArrayList<>();
        for (String part : text.split("\n", -1)) {
            while (part.length() > width) {
                lines.add(part.substring(0, width));
                part = part.substring(width);
            }
            lines.add(part);
        }
        return lines;
    }

    private static String formatRow(String[] cells, int[] widths) {
        StringBuilder sb = new StringBuilder("  |");
        for (int i = 0; i < cells.length; i++) {
            String cell = cells[i];
            boolean isNumeric = cell.matches("[-$]?[$]?[0-9,]+(\\.[0-9]+)?%?");
            sb.append(' ');
            if (isNumeric) {
                sb.append(repeat(' ', widths[i] - cell.length())).append(cell);
            } else {
                sb.append(cell).append(repeat(' ', widths[i] - cell.length()));
            }
            sb.append(" |");
        }
        return sb.toString();
    }

    public static String repeat(char ch, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(ch);
        }
        return sb.toString();
    }

    public static void header(String title) {
        System.out.println();
        System.out.println("== " + title + " " + repeat('=', Math.max(0, 60 - title.length())));
    }

    public static void ok(String msg) {
        System.out.println("  [OK] " + msg);
    }

    public static void error(String msg) {
        System.out.println("  [!] " + msg);
    }
}
