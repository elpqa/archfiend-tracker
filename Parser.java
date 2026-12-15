package archfiend;
import java.util.regex.*;
public final class Parser {
 public record Roll(boolean win,String item) {}
 private static final Pattern P=Pattern.compile("^(JACKPOT! You just DOUBLED|WOMP WOMP! You just DELETED) (?:an? )?(.+?)!$");
 public static Roll parse(String s){var m=P.matcher(s.strip());return m.matches()?new Roll(m.group(1).startsWith("JACKPOT"),m.group(2)):null;}
}
