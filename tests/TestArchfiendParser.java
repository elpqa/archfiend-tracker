import archfiend.Parser;
import java.util.*;

class TestArchfiendParser {
    private static int checks;

    static void equal(Object actual, Object expected, String caseName) {
        if (!Objects.equals(actual, expected))
            throw new AssertionError(caseName + " expected=" + expected + " actual=" + actual);
        checks++;
    }

    static void roll(String message, boolean win, String name, int quantity) {
        var result = Parser.parse(message);
        if (result == null) throw new AssertionError("Missed roll: " + message);
        equal(result.win(), win, message);
        var stack = Parser.stack(result.item());
        equal(stack.name(), name, message);
        equal(stack.quantity(), quantity, message);
    }

    static void key(String name, String expected, Set<String> known) {
        equal(Parser.priceKey(name, known), expected, name);
    }

    public static void main(String[] args) {
        // Existing tracker regressions.
        roll("WOMP WOMP! You just DELETED a Umber Key x2!", false, "Umber Key", 2);
        roll("WOMP WOMP! You just DELETED a ✦ Flawless Peridot Gemstone!", false, "Flawless Peridot Gemstone", 1);
        roll("JACKPOT! You just DOUBLED a ✦ Flawless Onyx Gemstone!", true, "Flawless Onyx Gemstone", 1);
        roll("JACKPOT! You just DOUBLED a Tungsten Key x2!", true, "Tungsten Key", 2);
        roll("JACKPOT! You just DOUBLED a Raw Cod! (2)", true, "Raw Cod", 1);
        roll("WOMP WOMP! You just DELETED a Raw Cod!", false, "Raw Cod", 1);

        // Simulated server roll variants: both outcomes for each spelling and level.
        String[] books = {
            "First Strike V", "First Strike 5", "First Strike Ⅴ",
            "Enchanted Book (First Strike V)", "Enchanted Book [First Strike 5]",
            "Enchanted Book: First Strike V", "First Strike V Book",
            "First Strike 5 Enchanted Book", "First Strike V (Enchanted Book)",
            "First Strike (5)", "First Strike [V]", "First Strike V x2",
            "Sharpness VII", "Sharpness 7", "Ultimate Wise V", "Soul Eater V",
            "Duplex V", "Prismatic V", "Dragon Tracer V", "Bobbin' Time V",
            "Turbo-Cacti V", "Cultivating X", "Hypothetical New Enchant IX",
            // Unknown details must not prevent counting the roll.
            "Enchanted Book"
        };
        for (String book : books) {
            var expected = Parser.stack(book);
            for (String ending : new String[]{"!", ".", "", "! (2)", ". (12)"}) {
                roll("WOMP WOMP! You just DELETED an " + book + ending, false, expected.name(), expected.quantity());
                roll("JACKPOT! You just DOUBLED " + book + ending, true, expected.name(), expected.quantity());
            }
        }
        roll("§cWOMP WOMP! §rYou just DELETED a §dFirst Strike V§r!", false, "First Strike V", 1);
        roll("  WOMP WOMP! You just DELETED a First Strike V!  ", false, "First Strike V", 1);
        roll("WOMP WOMP! You just DELETED a First Strike V! (2)", false, "First Strike V", 1);
        roll("WOMP WOMP! You just DELETED a First Strike 5!", false, "First Strike 5", 1);
        roll("WOMP WOMP! You just DELETED a Duplex 5!", false, "Duplex 5", 1);
        roll("JACKPOT! You just DOUBLED a Duplex 5 x2!", true, "Duplex 5", 2);
        roll("WOMP WOMP! You just DELETED a First Strike V×3!", false, "First Strike V", 3);
        roll("JACKPOT! You just DOUBLED an Enchanted Book - First Strike V!", true, "Enchanted Book - First Strike V", 1);
        // A book level in parentheses must not become a chat count.
        roll("WOMP WOMP! You just DELETED a First Strike (5)", false, "First Strike (5)", 1);
        equal(Parser.parse("Guild > Player: WOMP WOMP! You just DELETED a book!"), null, "ordinary chat");
        equal(Parser.parse("You just DELETED a First Strike V!"), null, "non-roll message");
        equal(Parser.parse("WOMP WOMP! You just DELETED !"), null, "empty item");

        Set<String> prices = Set.of(
            "enchantment first strike 5", "enchantment sharpness 7",
            "enchantment ultimate wise 5", "enchantment ultimate soul eater 5",
            "enchantment ultimate reiterate 5", "enchantment aiming 5",
            "enchantment pristine 5", "enchantment ultimate bobbin time 5",
            "enchantment turbo cacti 5", "enchantment cultivating 10",
            "enchantment hypothetical new enchant 9", "raw cod", "enchanted bookshelf",
            "hyperion", "tier 5"
        );
        for (int i=0;i<12;i++)
            key(books[i].toLowerCase(Locale.ROOT), "enchantment first strike 5", prices);
        key("sharpness vii", "enchantment sharpness 7", prices);
        key("sharpness 7", "enchantment sharpness 7", prices);
        key("ultimate wise v", "enchantment ultimate wise 5", prices);
        key("soul eater v", "enchantment ultimate soul eater 5", prices);
        key("ultimate soul eater 5", "enchantment ultimate soul eater 5", prices);
        key("duplex v", "enchantment ultimate reiterate 5", prices);
        key("duplex 5", "enchantment ultimate reiterate 5", prices);
        key("enchanted book - first strike v", "enchantment first strike 5", prices);
        key("ultimate duplex 5", "enchantment ultimate reiterate 5", prices);
        key("prismatic v", "enchantment pristine 5", prices);
        key("dragon tracer v", "enchantment aiming 5", prices);
        key("bobbin' time v", "enchantment ultimate bobbin time 5", prices);
        key("turbo-cacti 5", "enchantment turbo cacti 5", prices);
        key("cultivating x", "enchantment cultivating 10", prices);
        key("hypothetical new enchant ix", "enchantment hypothetical new enchant 9", prices);
        key("ENCHANTMENT_FIRST_STRIKE_5", "enchantment first strike 5", prices);
        key("first strike vi", "first strike vi", prices); // Never value at wrong tier.
        key("first strike iiii", "first strike iiii", prices); // Invalid numeral.
        key("enchanted book", "enchanted book", prices); // No specific enchant known.
        key("raw cod", "raw cod", prices);
        key("enchanted bookshelf", "enchanted bookshelf", prices);
        key("tier 5", "tier 5", prices);
        // Roman/Arabic generic coverage: no hardcoded enchantments or levels.
        String[] roman = {"I","II","III","IV","V","VI","VII","VIII","IX","X","XI","XII","XIII","XIV","XV","XVI","XVII","XVIII","XIX","XX"};
        for (int i=0;i<roman.length;i++) {
            String expected = "enchantment future book enchant " + (i+1);
            Set<String> available = Set.of(expected);
            key("Future Book Enchant " + roman[i], expected, available);
            key("Future Book Enchant " + (i+1), expected, available);
        }
        System.out.println(checks + " parser/price-key assertions passed");
    }
}
