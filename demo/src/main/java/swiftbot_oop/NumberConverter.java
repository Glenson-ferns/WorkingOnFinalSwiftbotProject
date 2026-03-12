public class NumberConverter {

    public static int hexToDecimal(String hex) {
        if (hex == null || hex.isEmpty()) {
            return 0;
        }
        String s = hex.trim().toUpperCase();
        int decimal = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int value;
            if (c >= '0' && c <= '9') {
                value = c - '0';
            } else {
                value = 10 + (c - 'A');
            }
            decimal = decimal * 16 + value;
        }
        return decimal;
    }

    public static String decimalToOctal(int decimal) {
        if (decimal == 0) return "0";
        if (decimal < 0) return "-" + decimalToOctal(-decimal);

        StringBuilder sb = new StringBuilder();
        while (decimal > 0) {
            int rem = decimal % 8;
            sb.append((char) ('0' + rem));
            decimal = decimal / 8;
        }
        return sb.reverse().toString();
    }

    public static String decimalToBinary(int decimal) {
        if (decimal == 0) return "0";
        if (decimal < 0) return "-" + decimalToBinary(-decimal);

        StringBuilder sb = new StringBuilder();
        while (decimal > 0) {
            int rem = decimal % 2;
            sb.append((char) ('0' + rem));
            decimal = decimal / 2;
        }
        return sb.reverse().toString();
    }
}
