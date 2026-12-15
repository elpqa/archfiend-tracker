package archfiend;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/** Separate, append-only roll history. Pre-0.7 statistics are never invented. */
final class RollHistory {
    record Entry(long time, boolean jackpot, String item, int quantity, double coins) {}

    private static final long IDLE_NANOS = 120_000_000_000L;
    private static final int DISPLAY_LIMIT = 10_000;
    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
        .withLocale(Locale.ROOT).withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DAY_DATE = DateTimeFormatter.ofPattern("yyyyMMdd")
        .withLocale(Locale.ROOT).withZone(ZoneOffset.UTC);
    private final Path directory;
    private final Path log;
    private final Deque<Entry> recent = new ArrayDeque<>();
    private Entry allTimeBestJackpot, allTimeWorstDelete;
    private long sessionStart = System.currentTimeMillis();
    private long activeNanos;
    private long lastTickNanos = System.nanoTime();
    private long lastRollNanos;
    private String lastRawMessage = "";
    private long lastRawNanos;
    private int sessionStreak;
    private boolean sessionStreakWin;
    private int sessionBestWinStreak, sessionBestLossStreak;

    RollHistory(Path directory) {
        this.directory = directory;
        this.log = directory.resolve("history-v7.jsonl");
        loadRecent();
    }

    private void loadRecent() {
        if (!Files.isRegularFile(log)) return;
        try (BufferedReader reader = Files.newBufferedReader(log, StandardCharsets.UTF_8)) {
            for (String line; (line = reader.readLine()) != null;) {
                Entry entry = decode(line);
                if (entry == null) continue;
                trackBest(entry);
                recent.addLast(entry);
                if (recent.size() > DISPLAY_LIMIT) recent.removeFirst();
            }
        } catch (IOException e) {
            System.err.println("Archfiend history load failed: " + e);
        }
    }

    /** Only suppress immediately repeated copies of an identical incoming message. */
    boolean isDuplicate(String message) {
        long now = System.nanoTime();
        boolean duplicate = message.equals(lastRawMessage) && now - lastRawNanos < 150_000_000L;
        lastRawMessage = message;
        lastRawNanos = now;
        return duplicate;
    }

    void tick() {
        long now = System.nanoTime();
        if (lastRollNanos != 0 && now - lastRollNanos < IDLE_NANOS) {
            long elapsed = Math.max(0, now - lastTickNanos);
            activeNanos += Math.min(elapsed, 2_000_000_000L);
        }
        lastTickNanos = now;
    }

    void pauseActivity() {
        lastTickNanos = System.nanoTime();
        lastRollNanos = 0;
    }

    boolean recentlyActive() {
        return lastRollNanos != 0 && System.nanoTime() - lastRollNanos < IDLE_NANOS;
    }

    long activeSeconds() { return activeNanos / 1_000_000_000L; }
    long sessionStart() { return sessionStart; }
    int sessionStreak() { return sessionStreak; }
    boolean sessionStreakWin() { return sessionStreakWin; }
    int sessionBestWinStreak() { return sessionBestWinStreak; }
    int sessionBestLossStreak() { return sessionBestLossStreak; }

    private static long readLong(Properties p, String key, long fallback) {
        try { return Long.parseLong(p.getProperty(key)); } catch (Exception e) { return fallback; }
    }

    void storeSession(Properties p) {
        p.setProperty("session.start", Long.toString(sessionStart));
        p.setProperty("session.activeNanos", Long.toString(activeNanos));
        p.setProperty("session.streak", Integer.toString(sessionStreak));
        p.setProperty("session.streakWin", Boolean.toString(sessionStreakWin));
        p.setProperty("session.bestWin", Integer.toString(sessionBestWinStreak));
        p.setProperty("session.bestLoss", Integer.toString(sessionBestLossStreak));
    }

    void restoreSession(Properties p) {
        sessionStart = Math.max(0, Math.min(System.currentTimeMillis(), readLong(p,"session.start",System.currentTimeMillis())));
        activeNanos = Math.max(0, readLong(p,"session.activeNanos",0));
        sessionStreak = Math.max(0, getInt(p,"session.streak"));
        sessionStreakWin = Boolean.parseBoolean(p.getProperty("session.streakWin","false"));
        sessionBestWinStreak = Math.max(0, getInt(p,"session.bestWin"));
        sessionBestLossStreak = Math.max(0, getInt(p,"session.bestLoss"));
        // Never include offline time or reuse a monotonic clock across launches.
        lastTickNanos = System.nanoTime();
        lastRollNanos = 0;
    }

    void resetSession() {
        activeNanos = 0;
        lastTickNanos = System.nanoTime();
        lastRollNanos = 0;
        sessionStart = System.currentTimeMillis();
        sessionStreak = sessionBestWinStreak = sessionBestLossStreak = 0;
        sessionStreakWin = false;
    }

    void append(boolean jackpot, String rawStack, double recordedCoins, Properties lifetime) {
        tick();
        lastRollNanos = System.nanoTime();
        Parser.Stack stack = Parser.stack(rawStack);
        Entry entry = new Entry(System.currentTimeMillis(), jackpot, stack.name(), stack.quantity(), recordedCoins);
        trackBest(entry);
        recent.addLast(entry);
        if (recent.size() > DISPLAY_LIMIT) recent.removeFirst();
        if (sessionStreak > 0 && sessionStreakWin == jackpot) sessionStreak++;
        else { sessionStreak = 1; sessionStreakWin = jackpot; }
        if (jackpot) sessionBestWinStreak = Math.max(sessionBestWinStreak, sessionStreak);
        else sessionBestLossStreak = Math.max(sessionBestLossStreak, sessionStreak);
        updateLifetimeStreak(lifetime, jackpot);
        try {
            Files.createDirectories(directory);
            Files.writeString(log, encode(entry) + "\n", StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("Archfiend history append failed: " + e);
        }
    }

    private static int getInt(Properties properties, String key) {
        try { return Integer.parseInt(properties.getProperty(key, "0")); }
        catch (NumberFormatException e) { return 0; }
    }

    private void updateLifetimeStreak(Properties lifetime, boolean jackpot) {
        boolean lastWin = Boolean.parseBoolean(lifetime.getProperty("v7.streakWin", "false"));
        int current = getInt(lifetime, "v7.streakCount");
        current = current > 0 && lastWin == jackpot ? current + 1 : 1;
        lifetime.setProperty("v7.streakWin", Boolean.toString(jackpot));
        lifetime.setProperty("v7.streakCount", Integer.toString(current));
        String key = jackpot ? "v7.bestWinStreak" : "v7.bestLossStreak";
        lifetime.setProperty(key, Integer.toString(Math.max(current, getInt(lifetime, key))));
    }

    static int lifetimeBest(Properties properties, boolean jackpot) {
        return getInt(properties, jackpot ? "v7.bestWinStreak" : "v7.bestLossStreak");
    }

    List<Entry> view(boolean allSessions, int filter) {
        List<Entry> result = new ArrayList<>();
        for (Iterator<Entry> it = recent.descendingIterator(); it.hasNext();) {
            Entry entry = it.next();
            if (!allSessions && entry.time() < sessionStart) continue;
            if (filter == 1 && !entry.jackpot()) continue;
            if (filter == 2 && entry.jackpot()) continue;
            result.add(entry);
        }
        return result;
    }

    private void trackBest(Entry entry) {
        if (!Double.isFinite(entry.coins())) return;
        if (entry.jackpot() && (allTimeBestJackpot == null || entry.coins() > allTimeBestJackpot.coins())) allTimeBestJackpot = entry;
        if (!entry.jackpot() && (allTimeWorstDelete == null || entry.coins() > allTimeWorstDelete.coins())) allTimeWorstDelete = entry;
    }

    Entry biggest(boolean jackpot, boolean allSessions) {
        if (allSessions) return jackpot ? allTimeBestJackpot : allTimeWorstDelete;
        Entry best = null;
        for (Entry entry : recent) {
            if (entry.jackpot() != jackpot || !Double.isFinite(entry.coins())) continue;
            if (!allSessions && entry.time() < sessionStart) continue;
            if (best == null || entry.coins() > best.coins()) best = entry;
        }
        return best;
    }

    List<Entry> allEntries(boolean allSessions) {
        List<Entry> list=new ArrayList<>();
        if(Files.isRegularFile(log))try(var reader=Files.newBufferedReader(log,StandardCharsets.UTF_8)){
            for(String line;(line=reader.readLine())!=null;){Entry e=decode(line);if(e!=null&&(allSessions||e.time()>=sessionStart))list.add(e);}
        }catch(IOException e){System.err.println(e);}
        return list;
    }
    private static String encode(Entry entry) {
        JsonObject obj = new JsonObject();
        obj.addProperty("time", entry.time());
        obj.addProperty("jackpot", entry.jackpot());
        obj.addProperty("item", entry.item());
        obj.addProperty("quantity", entry.quantity());
        if (Double.isFinite(entry.coins())) obj.addProperty("coins", entry.coins());
        return obj.toString();
    }

    private static Entry decode(String line) {
        try {
            JsonObject obj = JsonParser.parseString(line).getAsJsonObject();
            return new Entry(obj.get("time").getAsLong(), obj.get("jackpot").getAsBoolean(),
                obj.get("item").getAsString(), obj.get("quantity").getAsInt(),
                obj.has("coins") && !obj.get("coins").isJsonNull() ? obj.get("coins").getAsDouble() : Double.NaN);
        } catch (Exception ignored) { return null; }
    }

    private static String csv(String s) {
        // Prevent spreadsheet applications from interpreting item names as formulas.
        String text = s;
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) text = "'" + text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    Path exportCsv() throws IOException {
        Path target = directory.resolve("exports").resolve("archfiend-history-" + FILE_DATE.format(Instant.now()) + ".csv");
        Files.createDirectories(target.getParent());
        try (BufferedWriter writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
            writer.write("timestamp_utc,outcome,item,quantity,recorded_gross_coins,recorded_signed_coins\n");
            if (Files.isRegularFile(log)) {
                try (BufferedReader reader = Files.newBufferedReader(log, StandardCharsets.UTF_8)) {
                    for (String line; (line = reader.readLine()) != null;) {
                        Entry e = decode(line);
                        if (e == null) continue;
                        String value = Double.isFinite(e.coins()) ? Double.toString(e.coins()) : "";
                        String signed = Double.isFinite(e.coins()) ? Double.toString(e.jackpot() ? e.coins() : -e.coins()) : "";
                        writer.write(Instant.ofEpochMilli(e.time()) + "," + (e.jackpot() ? "JACKPOT" : "DELETE") + "," + csv(e.item()) + "," + e.quantity() + "," + value + "," + signed + "\n");
                    }
                }
            }
        }
        return target;
    }

    Path backup(boolean force) throws IOException {
        String day = force ? FILE_DATE.format(Instant.now())+"-"+System.currentTimeMillis()%1000 : DAY_DATE.format(Instant.now());
        Path destination = directory.resolve("backups").resolve(day);
        if (!force && Files.isDirectory(destination)) return destination;
        Files.createDirectories(destination);
        for(Path source:DataFiles.data(directory))Files.copy(source,destination.resolve(source.getFileName()),StandardCopyOption.REPLACE_EXISTING);
        List<Path> older = new ArrayList<>();
        try (DirectoryStream<Path> directories = Files.newDirectoryStream(directory.resolve("backups"))) {
            for (Path path : directories) if (Files.isDirectory(path)&&path.getFileName().toString().matches("[0-9]{8}")) older.add(path);
        }
        older.sort(Comparator.reverseOrder());
        for (int i = 5; i < older.size(); i++) {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(older.get(i))) {
                for (Path child : files) Files.deleteIfExists(child);
            }
            Files.deleteIfExists(older.get(i));
        }
        return destination;
    }

    static String time(long seconds) {
        long hours = seconds / 3600;
        return String.format(Locale.ROOT, "%02d:%02d:%02d", hours, (seconds / 60) % 60, seconds % 60);
    }

    static String stamp(long millis) {
        return DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneOffset.UTC)
            .format(Instant.ofEpochMilli(millis));
    }
}
