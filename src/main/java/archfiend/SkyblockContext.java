package archfiend;
import java.util.Locale;
/** Fail closed: require an official Hypixel hostname and a SkyBlock sidebar. */
final class SkyblockContext {
 static boolean hypixelHost(String address){
  if(address==null)return false;
  String host=address.strip().toLowerCase(Locale.ROOT).replaceFirst(":\\d+$", "").replaceFirst("\\.$", "");
  return host.equals("hypixel.net")||host.endsWith(".hypixel.net");
 }
 static boolean skyblockTitle(String title){
  if(title==null)return false;
  String clean=title.replaceAll("§.", "").strip().toUpperCase(Locale.ROOT);
  return clean.matches("SKYBLOCK(?:[^\\p{L}\\p{N}].*)?");
 }
}
