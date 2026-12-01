package microgrid.app;

import java.util.Scanner;

/**
 * Reads what the user types, safely. Every method keeps asking until the input is valid,
 * so a typo never crashes the program (EXCEPTION HANDLING with try / catch).
 */
public final class Console {

    private final Scanner in = new Scanner(System.in);

    /** Thrown when the input stream ends (e.g. Ctrl+Z / Ctrl+D), so the program can stop cleanly. */
    public static final class InputClosed extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    public String text(String prompt) {
        System.out.print(prompt);
        if (!in.hasNextLine()) throw new InputClosed();
        return in.nextLine().trim();
    }

    /** A whole number between min and max (inclusive). */
    public int number(String prompt, int min, int max) {
        while (true) {
            String s = text(prompt);
            try {
                int v = Integer.parseInt(s);
                if (v >= min && v <= max) return v;
            } catch (NumberFormatException ignored) {
                // not a number: fall through to the message below
            }
            System.out.println("  Please type a number from " + min + " to " + max + ".");
        }
    }

    /** A decimal number between min and max. */
    public double decimal(String prompt, double min, double max) {
        while (true) {
            String s = text(prompt);
            try {
                double v = Double.parseDouble(s);
                if (v >= min && v <= max) return v;
            } catch (NumberFormatException ignored) {
                // not a number
            }
            System.out.printf("  Please type a number from %.0f to %.0f.%n", min, max);
        }
    }

    /** Hour 0..23 as "19:00". */
    public static String hh(int hour) {
        return String.format("%02d:00", hour);
    }
}
