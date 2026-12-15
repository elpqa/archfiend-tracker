package archfiend;
import java.util.regex.*;
public final class Parser {
 public record Roll(boolean win,String item) {}
 public record Stack(String name,int quantity) {}
 private static final Pattern Q=Pattern.compile("(?i)\\s*[x×]\\s*([0-9,]+)$");
 public static Stack stack(String raw){String name=raw.replaceAll("§.","").strip();int quantity=1;var m=Q.matcher(name);if(m.find()){try{quantity=Math.max(1,Integer.parseInt(m.group(1).replace(",","")));name=name.substring(0,m.start()).strip();}catch(NumberFormatException ignored){}}name=name.replaceFirst("^[^\\p{L}\\p{N}]+","").strip();return new Stack(name,quantity);}
 private static final Pattern P=Pattern.compile("^(JACKPOT! You just DOUBLED|WOMP WOMP! You just DELETED) (?:an? )?(.+?)!$");
 public static Roll parse(String s){var m=P.matcher(s.strip());return m.matches()?new Roll(m.group(1).startsWith("JACKPOT"),m.group(2)):null;}
}
