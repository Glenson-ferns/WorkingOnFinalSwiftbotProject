import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;

import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;

/**
 * SessionLogger records every hex code that was scanned during a run and
 * writes a summary report to a text file when the session ends.
 *
 * The report includes:
 *   - Session start and end times
 *   - Each code in the order it was scanned, with its converted values
 *   - A count of total and unique codes
 *   - The codes listed in both original and alphabetically sorted order
 */
public class SessionLogger {

    // Used to build the log filename (dots instead of colons, safe for Windows/Linux paths)
    private static final DateTimeFormatter FILE_TS  = DateTimeFormatter.ofPattern("yyyy.MM.dd.HH.mm.ss");
    // Used for human-readable timestamps inside the log file
    private static final DateTimeFormatter HUMAN_TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * A simple private data class that pairs a hex code with the time it was scanned.
     * Only SessionLogger needs this structure, so it is kept private and nested here.
     */
    private static class Entry {
        String hex;
        LocalDateTime timeAdded;

        Entry(String hex, LocalDateTime timeAdded) {
            this.hex       = hex;
            this.timeAdded = timeAdded;
        }
    }

    private ArrayList<Entry> sessionHistory; // all codes scanned in this run, in order
    private LocalDateTime sessionStart;      // recorded once when the logger is created

    /**
     * Constructor — captures the start time of the session immediately.
     */
    public SessionLogger() {
        this.sessionHistory = new ArrayList<>();
        this.sessionStart   = LocalDateTime.now();
    }

    /**
     * Records a hex code and the current time into the session history.
     * Called by Main once for every code that passes QR validation.
     */
    public void addCodeToHistory(String hex) {
        sessionHistory.add(new Entry(hex, LocalDateTime.now()));
    }

    /**
     * Counts how many distinct hex values appear in the history.
     * Uses a manual search through a 'seen' list rather than a Set,
     * to keep the code simple and avoid extra imports.
     */
    private int countUnique() {
        ArrayList<String> seen = new ArrayList<>();
        for (int i = 0; i < sessionHistory.size(); i++) {
            String hex    = sessionHistory.get(i).hex;
            boolean found = false;
            for (int j = 0; j < seen.size(); j++) {
                if (seen.get(j).equals(hex)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                seen.add(hex); // first time we've seen this code, so add it
            }
        }
        return seen.size();
    }

    /**
     * Returns a new list of all scanned hex codes sorted alphabetically.
     * Uses a manual bubble sort so the algorithm is transparent.
     * The original sessionHistory list is not modified.
     */
    private ArrayList<String> getSortedHexCodes() {
        // Copy just the hex strings into a new list so we don't disturb the original order
        ArrayList<String> sorted = new ArrayList<>();
        for (int i = 0; i < sessionHistory.size(); i++) {
            sorted.add(sessionHistory.get(i).hex);
        }

        // Bubble sort: repeatedly swap adjacent elements that are in the wrong order
        for (int i = 0; i < sorted.size() - 1; i++) {
            for (int j = 0; j < sorted.size() - 1 - i; j++) {
                if (sorted.get(j).compareTo(sorted.get(j + 1)) > 0) {
                    String temp = sorted.get(j);
                    sorted.set(j, sorted.get(j + 1));
                    sorted.set(j + 1, temp);
                }
            }
        }
        return sorted;
    }

    /**
     * Formats a list of strings into a single readable line, e.g. [A1, FF, 3B].
     * Used at the bottom of the log file for a quick visual comparison.
     */
    private String buildListString(ArrayList<String> items) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(items.get(i));
        }
        sb.append("]");
        return sb.toString();
    }

    /**
     * Ends the session: writes the full report to a timestamped .txt file
     * and prints the file's location to the console.
     *
     * If no codes were scanned at all, the method skips writing the file and
     * just prints a message before exiting.
     */
    public void terminateSession() {
        System.out.println("\n--- Session Terminating ---");

        // Nothing to log if no codes were ever scanned
        if (sessionHistory.isEmpty()) {
            System.out.println("No valid codes were processed during this session.");
            System.out.println("Exiting application.");
            return;
        }

        ArrayList<String> sorted = getSortedHexCodes();
        int  uniqueCount = countUnique();

        // The filename includes a timestamp so each run produces a different file
        String fileName = "dance_log_" + LocalDateTime.now().format(FILE_TS) + ".txt";

        // try-with-resources ensures the file is always closed, even if an error occurs
        try (PrintWriter pw = new PrintWriter(new FileWriter(fileName, false))) {

            pw.println("--- SwiftBot Dance Session Report ---");
            pw.println("Session started: " + sessionStart.format(HUMAN_TS));
            pw.println("Session ended  : " + LocalDateTime.now().format(HUMAN_TS));
            pw.println();
            pw.println("Total codes processed : " + sessionHistory.size());
            pw.println("Unique codes detected : " + uniqueCount);
            pw.println();

            // Write every code in the original scan order, with all its converted values
            pw.println("Entries (original order):");
            pw.println(String.format("%3s  %-19s  %-4s  %-6s  %-6s", "#", "Timestamp", "Hex", "Dec", "Oct/Bin"));
            for (int i = 0; i < sessionHistory.size(); i++) {
                Entry  e   = sessionHistory.get(i);
                int    dec = NumberConverter.hexToDecimal(e.hex);
                String oct = NumberConverter.decimalToOctal(dec);
                String bin = NumberConverter.decimalToBinary(dec);
                pw.println(String.format("%3d  %-19s  %-4s  %-4d  %s/%s",
                        (i + 1), e.timeAdded.format(HUMAN_TS), e.hex, dec, oct, bin));
            }

            pw.println();
            pw.println("Summary (sorted):");
            for (int i = 0; i < sorted.size(); i++) {
                pw.println(String.format("%2d. %s", (i + 1), sorted.get(i)));
            }

            // Rebuild the original-order list of just the hex strings for the footer comparison
            ArrayList<String> original = new ArrayList<>();
            for (int i = 0; i < sessionHistory.size(); i++) {
                original.add(sessionHistory.get(i).hex);
            }

            pw.println();
            pw.println("Original order: " + buildListString(original));
            pw.println("Sorted order  : " + buildListString(sorted));

            System.out.println("Log saved to: " + new File(fileName).getAbsolutePath());

        } catch (IOException e) {
            System.out.println("Failed to write log file: " + e.getMessage());
        }

        System.out.println("Exiting application.");
    }
}
