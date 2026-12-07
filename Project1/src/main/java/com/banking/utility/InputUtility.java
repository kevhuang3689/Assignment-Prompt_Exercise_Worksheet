
package com.banking.utility;

import java.math.BigDecimal;
import java.util.Scanner;

public class InputUtility {

    private static final Scanner scanner = new Scanner(System.in);

    public static String readString(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    public static int readInt(String prompt) {
        while (true) {
            try {
                return Integer.parseInt(readString(prompt));
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid integer.");
            }
        }
    }

    public static long readLong(String prompt) {
        while (true) {
            try {
                return Long.parseLong(readString(prompt));
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            }
        }
    }

    public static BigDecimal readBigDecimal(String prompt) {
        while (true) {
            try {
                return new BigDecimal(readString(prompt));
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid amount.");
            }
        }
    }

    /** Re-prompts until the whole line matches the regex. */
    public static String readMatching(
            String prompt,
            String regex,
            String errorMessage) {

        while (true) {
            String value = readString(prompt);

            if (value.matches(regex)) {
                return value;
            }

            System.out.println(errorMessage);
        }
    }
}
