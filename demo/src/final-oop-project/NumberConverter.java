
public class NumberConverter {

    /**
     * Convert a hex string (e.g. "FF") to a decimal integer.
     * Returns 0 for null or empty input.
     */
    public static int hexToDecimal(String hex) {
        if (hex == null || hex.isEmpty()) {
            return 0;
        }
        String s = hex.trim().toUpperCase();
        int decimal = 0;
        // Process each character left-to-right and accumulate the value
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int digitValue;
            if (c >= '0' && c <= '9') {
                // 0-9 -> 0..9
                digitValue = c - '0';
            } else {
                // A-F -> 10..15
                digitValue = 10 + (c - 'A');
            }
            decimal = decimal * 16 + digitValue;
        }
        return decimal;
    }

    /**
     * Converts a decimal integer into its octal (base-8) string representation.
     *
     * Repeatedly divides by 8 and collects the remainders, then reverses
     * the result because the remainders come out least-significant-digit first.
     * Negative numbers are handled by converting the absolute value and prepending '-'.
     */
    public static String decimalToOctal(int decimal) {
        if (decimal == 0) return "0";
        if (decimal < 0) return "-" + decimalToOctal(-decimal);

        StringBuilder sb = new StringBuilder();
        while (decimal > 0) {
            int remainder = decimal % 8; // lowest octal digit at this point
            sb.append((char) ('0' + remainder));
            decimal = decimal / 8;       // move to the next higher digit
        }
        return sb.reverse().toString(); // digits were added LSB-first, so reverse
    }

    /**
     * Converts a decimal integer into its binary (base-2) string representation.
     *
     * Uses the same repeated-remainder approach as decimalToOctal, but divides
     * by 2 instead of 8. The resulting binary string is used by DanceRoutine
     * to decide the sequence of robot moves.
     */
    public static String decimalToBinary(int decimal) {
        if (decimal == 0) return "0";
        if (decimal < 0) return "-" + decimalToBinary(-decimal);

        StringBuilder sb = new StringBuilder();
        while (decimal > 0) {
            int remainder = decimal % 2; // lowest binary digit at this point
            sb.append((char) ('0' + remainder));
            decimal = decimal / 2;       // move to the next higher digit
        }
        return sb.reverse().toString(); // digits were added LSB-first, so reverse
    }
}
