package archfiend;
import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;
final class Market {
 record Snapshot(Map<String,Double> instant,Map<String,Double> order,Map<String,Integer> rarityColors,Map<String,String> instantSources,Map<String,String> orderSources,long time){}
 private volatile Snapshot data=new Snapshot(Map.of(),Map.of(),Map.of(),Map.of(),Map.of(),0);
 private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
 private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"Archfiend market");t.setDaemon(true);return t;});
 private final Path cache=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("archfiend-tracker/market-v6.json");
 private volatile String status="Loading prices";
 private final java.util.concurrent.atomic.AtomicBoolean queued=new java.util.concurrent.atomic.AtomicBoolean();
 static String normalize(String s){return s.replaceAll("§.","").replace('’','\'').strip().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);}
 Snapshot snapshot(){return data;}
 String status(){return status;}
 String age(){return data.time()==0?"No cache yet":(System.currentTimeMillis()-data.time())/60000+" min since refresh";}
 String source(String name,boolean order){var snap=data;var values=order?snap.order():snap.instant();String key=Parser.priceKey(normalize(name),values.keySet());return (order?snap.orderSources():snap.instantSources()).getOrDefault(key,"Unknown source");}
 private volatile String updateStatus="Not checked";private volatile boolean updateAvailable=false;
 String updateStatus(){return updateStatus;}boolean updateAvailable(){return updateAvailable;}
 void checkUpdates(){worker.execute(()->{try{var o=get("https://api.github.com/repos/violetssoblue/archfiend-tracker/releases/latest");String tag=o.get("tag_name").getAsString();updateAvailable=newer(tag);updateStatus=updateAvailable?"Update available: "+tag:"Latest release: "+tag;}catch(Exception e){updateStatus="No release information available";}});}
 static boolean newer(String tag){String v=tag.replaceFirst("^v","");if(!v.matches("[0-9]+\\.[0-9]+\\.[0-9]+"))return false;try{String[] p=v.split("\\.");int a=Integer.parseInt(p[0]),b=Integer.parseInt(p[1]),c=Integer.parseInt(p[2]);return a>1||(a==1&&(b>0||c>1));}catch(Exception e){return false;}}

 private volatile boolean active;
 private long lastAutomaticAttempt;
 void setActive(boolean value){active=value;}
 void start(){worker.execute(this::load);worker.scheduleWithFixedDelay(()->{
  if(!active)return;
  long now=System.nanoTime();
  if(lastAutomaticAttempt==0||now-lastAutomaticAttempt>=TimeUnit.MINUTES.toNanos(5)){
   lastAutomaticAttempt=now;refresh();
  }
 },0,1,TimeUnit.SECONDS);}
 void request(){if(queued.compareAndSet(false,true))worker.execute(()->{try{refresh();}finally{queued.set(false);}});}
 void stop(){worker.shutdownNow();}
 private JsonObject get(String url)throws Exception{var r=http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("User-Agent","ArchfiendTracker/1.0.1").build(),HttpResponse.BodyHandlers.ofString());if(r.statusCode()!=200)throw new IllegalStateException("HTTP "+r.statusCode());return JsonParser.parseString(r.body()).getAsJsonObject();}
 private JsonObject fetch(String url,String key){try{var o=get(url);return key==null?o:o.getAsJsonObject(key);}catch(Exception e){System.err.println("Archfiend market: "+e);return null;}}
 private static double num(JsonObject o,String k){try{double n=o.get(k).getAsDouble();return Double.isFinite(n)&&n>0?n:Double.NaN;}catch(Exception e){return Double.NaN;}}
 private static double fallback(double a,double b){return Double.isFinite(a)?a:b;}
 private static void put(Map<String,Double> m,String k,double v){if(Double.isFinite(v))m.put(k,v);}
 private void refresh(){try{
 var catalog=get("https://api.hypixel.net/v2/resources/skyblock/items").getAsJsonArray("items");
 var bz=fetch("https://api.hypixel.net/v2/skyblock/bazaar","products");var ah=fetch("https://lb.tricked.dev/lowestbins",null);
 if(bz==null&&ah==null){status="Market unavailable; previous cache retained";return;}
 Map<String,Double> a=new HashMap<>(),b=new HashMap<>();Map<String,Integer> colors=new HashMap<>();Map<String,String> sa=new HashMap<>(),sb=new HashMap<>();Map<String,String> names=new HashMap<>();Set<String> ambiguous=new HashSet<>(),ids=new HashSet<>();
 for(var e:catalog){var o=e.getAsJsonObject();String id=o.get("id").getAsString();ids.add(id);String name=normalize(o.get("name").getAsString());if(o.has("tier"))colors.put(name,rarityColor(o.get("tier").getAsString()));String old=names.putIfAbsent(name,id);if(old!=null&&!old.equals(id))ambiguous.add(name);double npc=num(o,"npc_sell_price");double[] p=values(id,npc,bz,ah);put(a,name,p[0]);put(b,name,p[1]);sources(name,id,bz,ah,sa,sb);}
 if(bz!=null)ids.addAll(bz.keySet());if(ah!=null)ids.addAll(ah.keySet());
 for(String id:ids){String name=normalize(id.replace('_',' '));double[] p=values(id,Double.NaN,bz,ah);if(!names.containsKey(name)){put(a,name,p[0]);put(b,name,p[1]);sources(name,id,bz,ah,sa,sb);}if(name.startsWith("shard ")){String alias=name.substring(6)+" shard";if(!names.containsKey(alias)){put(a,alias,p[0]);put(b,alias,p[1]);sources(alias,id,bz,ah,sa,sb);}}}
 if(a.containsKey("raw fish"))a.putIfAbsent("raw cod",a.get("raw fish"));if(b.containsKey("raw fish"))b.putIfAbsent("raw cod",b.get("raw fish"));ambiguous.forEach(k->{a.remove(k);b.remove(k);});
 // Exact, level-specific Bazaar keys take precedence over ambiguous catalogue names.
 if(bz!=null)for(String id:bz.keySet())if(id.startsWith("ENCHANTMENT_")){String key=normalize(id.replace('_',' '));a.remove(key);b.remove(key);double[] p=values(id,Double.NaN,bz,ah);put(a,key,p[0]);put(b,key,p[1]);sources(key,id,bz,ah,sa,sb);}
 data=new Snapshot(Map.copyOf(a),Map.copyOf(b),Map.copyOf(colors),Map.copyOf(sa),Map.copyOf(sb),System.currentTimeMillis());status="Priced names: "+a.size()+" | Bazaar: "+(bz!=null?"OK":"offline")+" | AH: "+(ah!=null?"OK":"offline");save();
 }catch(Exception e){status="Refresh failed; previous cache retained";System.err.println("Archfiend market: "+e);}}
 private void sources(String name,String id,JsonObject bz,JsonObject ah,Map<String,String> a,Map<String,String> b){try{if(bz!=null&&bz.has(id)){var q=bz.getAsJsonObject(id).getAsJsonObject("quick_status");a.put(name,Double.isFinite(num(q,"sellPrice"))?"Bazaar instant":"NPC");b.put(name,Double.isFinite(num(q,"buyPrice"))?"Bazaar order":"NPC");return;}}catch(Exception ignored){}String s=Double.isFinite(num(ah,id))?"AH lowest BIN":"NPC";a.put(name,s);b.put(name,s);}
 private Map<String,String> readSources(JsonObject o,String key){Map<String,String> m=new HashMap<>();if(o.has(key)){var v=o.getAsJsonObject(key);for(String k:v.keySet())m.put(k,v.get(k).getAsString());}return Map.copyOf(m);}
 private double[] values(String id,double npc,JsonObject bz,JsonObject ah){try{if(bz!=null&&bz.has(id)){var q=bz.getAsJsonObject(id).getAsJsonObject("quick_status");return new double[]{fallback(num(q,"sellPrice"),npc),fallback(num(q,"buyPrice"),npc)};}}catch(Exception ignored){}double v=fallback(num(ah,id),npc);return new double[]{v,v};}
 private void load(){try{var o=JsonParser.parseString(Files.readString(cache)).getAsJsonObject();long time=o.get("time").getAsLong();if(System.currentTimeMillis()-time>86400000)return;data=new Snapshot(read(o.getAsJsonObject("instant")),read(o.getAsJsonObject("order")),o.has("colors")?readColors(o.getAsJsonObject("colors")):Map.of(),readSources(o,"instantSources"),readSources(o,"orderSources"),time);status="Cached prices; refreshing";}catch(Exception ignored){}}
 private Map<String,Double> read(JsonObject o){Map<String,Double> m=new HashMap<>();for(String k:o.keySet())put(m,k,num(o,k));return Map.copyOf(m);}
 private Map<String,Integer> readColors(JsonObject object){Map<String,Integer> result=new HashMap<>();for(String key:object.keySet())try{result.put(key,object.get(key).getAsInt());}catch(Exception ignored){}return Map.copyOf(result);}
 /** SkyBlock catalogue rarity palette. Non-catalogue items fall back to white. */
 private static int rarityColor(String tier){return switch(tier.toUpperCase(Locale.ROOT)){
  case "COMMON" -> 0xFFFFFFFF;
  case "UNCOMMON" -> 0xFF55FF55;
  case "RARE" -> 0xFF5555FF;
  case "EPIC" -> 0xFFAA00AA;
  case "LEGENDARY" -> 0xFFFFAA00;
  case "MYTHIC" -> 0xFFFF55FF;
  case "DIVINE" -> 0xFF55FFFF;
  case "SPECIAL" -> 0xFFFF5555;
  case "VERY_SPECIAL" -> 0xFFFF5555;
  default -> 0xFFFFFFFF;
 };}
 int itemColor(String rawName){return data.rarityColors().getOrDefault(normalize(Parser.stack(rawName.replaceFirst(" \\(\\d+\\)$", "")).name()),0xFFFFFFFF);}
 private void save(){try{Files.createDirectories(cache.getParent());var o=new JsonObject();var gson=new Gson();o.addProperty("time",data.time());o.add("instant",gson.toJsonTree(data.instant()));o.add("order",gson.toJsonTree(data.order()));o.add("colors",gson.toJsonTree(data.rarityColors()));o.add("instantSources",gson.toJsonTree(data.instantSources()));o.add("orderSources",gson.toJsonTree(data.orderSources()));Files.writeString(cache,gson.toJson(o));}catch(Exception e){System.err.println(e);}}
}
