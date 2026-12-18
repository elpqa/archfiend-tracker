package archfiend;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Parses raw server roll messages independently of the market catalogue. */
public final class Parser {
    public record Roll(boolean win, String item) {}
    public record Stack(String name, int quantity) {}

    private static final Pattern ROLL = Pattern.compile(
        "^(JACKPOT!\\s+You\\s+just\\s+DOUBLED|WOMP\\s+WOMP!\\s+You\\s+just\\s+DELETED)\\s+(?:an?\\s+)?(.+)$",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);
    // Only a counter AFTER sentence punctuation is a chat-compaction counter.
    private static final Pattern COMPACT_SUFFIX = Pattern.compile("[!.]\\s*\\(\\s*[0-9,]+\\s*\\)\\s*$");
    private static final Pattern QUANTITY = Pattern.compile("(?i)(?:\\s+x\\s*|\\s*×\\s*)([0-9,]+)$");
    private static final Pattern LEVEL = Pattern.compile(
        "^(.+?)\\s+([0-9]+|[ivxlcdm]+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern ROMAN = Pattern.compile(
        "M{0,3}(CM|CD|D?C{0,3})(XC|XL|L?X{0,3})(IX|IV|V?I{0,3})");

    private Parser() {}

    private static String clean(String raw) {
        return raw == null ? "" : raw.replaceAll("§.", "")
            .replaceAll("\\p{Cf}", "")
            .replaceAll("(?U)\\s+", " ").strip();
    }

    public static Roll parse(String raw) {
        var m = ROLL.matcher(clean(raw));
        if (!m.matches()) return null;
        String item = COMPACT_SUFFIX.matcher(m.group(2)).replaceFirst("");
        item = item.replaceFirst("[!.]+$", "").strip();
        if (item.isEmpty()) return null;
        return new Roll(m.group(1).regionMatches(true, 0, "JACKPOT", 0, 7), item);
    }

    public static Stack stack(String raw) {
        String name = clean(raw);
        int quantity = 1;
        var m = QUANTITY.matcher(name);
        if (m.find()) {
            try {
                quantity = Math.max(1, Integer.parseInt(m.group(1).replace(",", "")));
                name = name.substring(0, m.start()).strip();
            } catch (NumberFormatException ignored) {}
        }
        name = name.replaceFirst("^[^\\p{L}\\p{N}]+", "").strip();
        return new Stack(name, quantity);
    }

    private static int romanValue(char c) {
        return switch (c) {
            case 'I' -> 1; case 'V' -> 5; case 'X' -> 10; case 'L' -> 50;
            case 'C' -> 100; case 'D' -> 500; case 'M' -> 1000; default -> 0;
        };
    }

    static int level(String token) {
        if (token.matches("[0-9]+")) {
            try { return Math.max(0, Integer.parseInt(token)); }
            catch (NumberFormatException ignored) { return 0; }
        }
        String roman = token.toUpperCase(Locale.ROOT);
        if (roman.isEmpty() || !ROMAN.matcher(roman).matches()) return 0;
        int total = 0;
        for (int i = 0; i < roman.length(); i++) {
            int n = romanValue(roman.charAt(i));
            total += i + 1 < roman.length() && n < romanValue(roman.charAt(i + 1)) ? -n : n;
        }
        return total;
    }

    /**
     * Returns possible Bazaar ID keys for a *single* enchantment.
     * No hardcoded list of levels or ordinary enchantments; a candidate must exist
     * in the current price table before it can be used.
     */
    public static List<String> enchantmentKeys(String raw) {
        String name = Normalizer.normalize(stack(raw).name(), Normalizer.Form.NFKC)
            .toLowerCase(Locale.ROOT).replace('’', '\'');
        name = name.replaceFirst("^(?:enchanted\\s+book|enchantment\\s+book|book)(?:\\s*[:–—-]\\s*|\\s+|(?=[(\\[]))", "");
        name = name.replaceFirst("\\s+(?:\\(\\s*|\\[\\s*)?(?:enchanted\\s+)?book(?:\\s*[)\\]])?$", "").strip();
        name = name.replaceFirst("^enchantment[\\s_]+", "");
        name = name.replaceFirst("^[\\[(]\\s*", "").replaceFirst("\\s*[\\])]+$", "").strip();
        // Also accept "First Strike (5)" and "First Strike [V]".
        name = name.replaceAll("[\\[(]", " ").replaceAll("[\\])]", " ");
        name = name.replace('\'', ' ').replaceAll("[_\\p{Pd}]", " ").replaceAll("\\s+", " ").strip();
        // Bobbin' Time's apostrophe is a separator, not a separate word in the ID.
        var match = LEVEL.matcher(name);
        if (!match.matches()) return List.of();
        String enchantment = match.group(1).strip();
        int lvl = level(match.group(2));
        if (lvl == 0 || !enchantment.matches("[a-z][a-z0-9 ]*")) return List.of();

        String core = enchantment.startsWith("ultimate ") ? enchantment.substring(9) : enchantment;
        String special = switch (core) {
            case "duplex" -> "ultimate reiterate";
            case "dragon tracer" -> "aiming";
            case "prismatic" -> "pristine";
            default -> null;
        };
        Set<String> candidates = new LinkedHashSet<>();
        if (special != null) candidates.add("enchantment " + special + " " + lvl);
        candidates.add("enchantment " + enchantment + " " + lvl);
        if (!enchantment.startsWith("ultimate "))
            candidates.add("enchantment ultimate " + enchantment + " " + lvl);
        return List.copyOf(candidates);
    }

    /** Resolve only known market keys, preserving exact ordinary-item matches. */
    public static String priceKey(String normalizedItem, Set<String> knownKeys) {
        if (knownKeys.contains(normalizedItem)) return normalizedItem;
        for (String candidate : enchantmentKeys(normalizedItem))
            if (knownKeys.contains(candidate)) return candidate;
        return normalizedItem;
    }
}
