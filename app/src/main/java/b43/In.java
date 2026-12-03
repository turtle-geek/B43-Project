package b43;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public final class In {
    private static final BufferedReader READER =
            new BufferedReader(new InputStreamReader(System.in));

    private In() {}

    public static String line(String prompt) {
        System.out.print(prompt);
        System.out.flush();
        try {
            String s = READER.readLine();
            if (s == null) {
                System.out.println();
                System.out.println("Input closed. Goodbye.");
                System.exit(0);
            }
            return s.trim();
        } catch (IOException e) {
            throw new AppException("Could not read input: " + e.getMessage());
        }
    }

    public static String nonEmpty(String prompt) {
        while (true) {
            String input = line(prompt);
            if (!input.isEmpty()) {
                return input;
            }
            System.out.println("  Please enter a value.");
        }
    }

    public static String multiline(String prompt) {
        System.out.println(prompt + " (finish with a line containing only '.')");
        StringBuilder sb = new StringBuilder();
        while (true) {
            String nextLine = line("");
            if (nextLine.equals(".")) {
                break;
            }
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(nextLine);
        }
        return sb.toString();
    }

    public static int integer(String prompt) {
        while (true) {
            String input = line(prompt);
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("  Please enter a whole number.");
            }
        }
    }

    public static int positiveInt(String prompt) {
        while (true) {
            int val = integer(prompt);
            if (val > 0) {
                return val;
            }
            System.out.println("  Please enter a number greater than 0.");
        }
    }

    public static BigDecimal money(String prompt) {
        while (true) {
            String input = line(prompt);
            try {
                BigDecimal val = new BigDecimal(input);
                if (val.signum() > 0 && val.scale() <= 2) {
                    return val;
                }
                System.out.println("  Enter a positive amount with at most 2 decimals.");
            } catch (NumberFormatException e) {
                System.out.println("  Please enter a number.");
            }
        }
    }

    public static Double optionalDouble(String prompt, Double defaultVal) {
        while (true) {
            String input = line(prompt);
            if (input.isEmpty()) {
                return defaultVal;
            }
            try {
                double val = Double.parseDouble(input);
                if (val >= 0) {
                    return val;
                }
                System.out.println("  Please enter a non-negative number.");
            } catch (NumberFormatException e) {
                System.out.println("  Please enter a number.");
            }
        }
    }

    public static Date date(String prompt) {
        while (true) {
            String input = line(prompt);
            try {
                return Date.valueOf(LocalDate.parse(input));
            } catch (DateTimeParseException e) {
                System.out.println("  Use the format YYYY-MM-DD.");
            }
        }
    }

    public static boolean yes(String prompt) {
        String input = line(prompt + " [y/N]: ");
        return input.equalsIgnoreCase("y") || input.equalsIgnoreCase("yes");
    }

    public static String symbol(String prompt) {
        while (true) {
            String input = line(prompt).toUpperCase();
            if (input.matches("[A-Z.\\-]{1,5}")) {
                return input;
            }
            System.out.println("  A symbol is 1-5 letters, e.g. AAPL.");
        }
    }
}
