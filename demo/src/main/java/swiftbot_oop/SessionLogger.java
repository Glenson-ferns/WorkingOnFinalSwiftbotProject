import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;

public class SessionLogger {

    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyy.MM.dd.HH.mm.ss");
    private static final DateTimeFormatter HUMAN_TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static class Entry {
        final String hex;
        final LocalDateTime timeAdded;
        Entry(String hex, LocalDateTime timeAdded) { this.hex = hex; this.timeAdded = timeAdded; }
    }

    private List<Entry> sessionHistory = new ArrayList<>();
    private final LocalDateTime sessionStart;

    public SessionLogger() { this.sessionStart = LocalDateTime.now(); }

    public void addCodeToHistory(String hex) {
        sessionHistory.add(new Entry(hex, LocalDateTime.now()));
    }

    public void terminateSession() {
        System.out.println("\n--- Session Terminating ---");

        if (sessionHistory.isEmpty()) {
            System.out.println("No valid codes were processed during this session.");
            System.out.println("Exiting application.");
            return;
        }
        // Prepare summary data
        List<String> original = new ArrayList<>();
        for (Entry e : sessionHistory) original.add(e.hex);

        List<String> sorted = new ArrayList<>(original);
        Collections.sort(sorted);

        Set<String> unique = new LinkedHashSet<>(original);

        String formattedDate = LocalDateTime.now().format(FILE_TS);
        String fileName = "dance_log_" + formattedDate + ".txt";

        try (PrintWriter pw = new PrintWriter(new FileWriter(fileName, false))) {
            pw.println("--- SwiftBot Dance Session Report ---");
            pw.println("Session started: " + sessionStart.format(HUMAN_TS));
            pw.println("Session ended  : " + LocalDateTime.now().format(HUMAN_TS));
            pw.println();
            pw.println("Total codes processed : " + original.size());
            pw.println("Unique codes detected : " + unique.size());
            pw.println();

            pw.println("Entries (original order):");
            pw.println(String.format("%3s  %-19s  %-4s  %-6s  %-6s","#","Timestamp","Hex","Dec","Oct/Bin"));
            int idx = 1;
            for (Entry e : sessionHistory) {
                String hex = e.hex;
                int dec = NumberConverter.hexToDecimal(hex);
                String oct = NumberConverter.decimalToOctal(dec);
                String bin = NumberConverter.decimalToBinary(dec);
                pw.println(String.format("%3d  %-19s  %-4s  %-4d  %s/%s",
                        idx++, e.timeAdded.format(HUMAN_TS), hex, dec, oct, bin));
            }

            pw.println();
            pw.println("Summary (sorted):");
            idx = 1;
            for (String s : sorted) pw.println(String.format("%2d. %s", idx++, s));

            pw.println();
            pw.println("Original order: " + original);
            pw.println("Sorted order  : " + sorted);

            System.out.println("Log saved to: " + new File(fileName).getAbsolutePath());
        } catch (IOException e) {
            System.out.println("Failed to write log file: " + e.getMessage());
        }

        System.out.println("Exiting application.");
    }
}

