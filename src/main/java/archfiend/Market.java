package archfiend;
import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;
final class Market {
 record Snapshot(Map<String,Double> instant,Map<String,Double> order,long time){}
 private volatile Snapshot data=new Snapshot(Map.of(),Map.of(),0);
 private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
 private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"Archfiend market");t.setDaemon(true);return t;});
 private final Path cache=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("archfiend-tracker/market-v6.json");
 private volatile String status="Loading prices";
 private final java.util.concurrent.atomic.AtomicBoolean queued=new java.util.concurrent.atomic.AtomicBoolean();
 static String normalize(String s){return s.replaceAll("§.","").replace('’','\'').strip().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);}
 Snapshot snapshot(){return data;}
 String status(){return status;}
 void start(){worker.execute(this::load);worker.scheduleWithFixedDelay(this::refresh,0,5,TimeUnit.MINUTES);}
 void request(){if(queued.compareAndSet(false,true))worker.execute(()->{try{refresh();}finally{queued.set(false);}});}
 void stop(){worker.shutdownNow();}
 private JsonObject get(String url)throws Exception{var r=http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("User-Agent","ArchfiendTracker/0.6.0").build(),HttpResponse.BodyHandlers.ofString());if(r.statusCode()!=200)throw new IllegalStateException("HTTP "+r.statusCode());return JsonParser.parseString(r.body()).getAsJsonObject();}
 private JsonObject fetch(String url,String key){try{var o=get(url);return key==null?o:o.getAsJsonObject(key);}catch(Exception e){System.err.println("Archfiend market: "+e);return null;}}
 private static double num(JsonObject o,String k){try{double n=o.get(k).getAsDouble();return Double.isFinite(n)&&n>0?n:Double.NaN;}catch(Exception e){return Double.NaN;}}
 private static double fallback(double a,double b){return Double.isFinite(a)?a:b;}
 private static void put(Map<String,Double> m,String k,double v){if(Double.isFinite(v))m.put(k,v);}
 private void refresh(){try{
 var catalog=get("https://api.hypixel.net/v2/resources/skyblock/items").getAsJsonArray("items");
 var bz=fetch("https://api.hypixel.net/v2/skyblock/bazaar","products");var ah=fetch("https://lb.tricked.dev/lowestbins",null);
 if(bz==null&&ah==null){status="Market unavailable; previous cache retained";return;}
 Map<String,Double> a=new HashMap<>(),b=new HashMap<>();Map<String,String> names=new HashMap<>();Set<String> ambiguous=new HashSet<>(),ids=new HashSet<>();
 for(var e:catalog){var o=e.getAsJsonObject();String id=o.get("id").getAsString();ids.add(id);String name=normalize(o.get("name").getAsString());String old=names.putIfAbsent(name,id);if(old!=null&&!old.equals(id))ambiguous.add(name);double npc=num(o,"npc_sell_price");double[] p=values(id,npc,bz,ah);put(a,name,p[0]);put(b,name,p[1]);}
 if(bz!=null)ids.addAll(bz.keySet());if(ah!=null)ids.addAll(ah.keySet());
 for(String id:ids){String name=normalize(id.replace('_',' '));double[] p=values(id,Double.NaN,bz,ah);if(!names.containsKey(name)){put(a,name,p[0]);put(b,name,p[1]);}if(name.startsWith("shard ")){String alias=name.substring(6)+" shard";if(!names.containsKey(alias)){put(a,alias,p[0]);put(b,alias,p[1]);}}}
 if(a.containsKey("raw fish"))a.putIfAbsent("raw cod",a.get("raw fish"));if(b.containsKey("raw fish"))b.putIfAbsent("raw cod",b.get("raw fish"));ambiguous.forEach(k->{a.remove(k);b.remove(k);});
 data=new Snapshot(Map.copyOf(a),Map.copyOf(b),System.currentTimeMillis());status="Priced names: "+a.size()+" | Bazaar: "+(bz!=null?"OK":"offline")+" | AH: "+(ah!=null?"OK":"offline");save();
 }catch(Exception e){status="Refresh failed; previous cache retained";System.err.println("Archfiend market: "+e);}}
 private double[] values(String id,double npc,JsonObject bz,JsonObject ah){try{if(bz!=null&&bz.has(id)){var q=bz.getAsJsonObject(id).getAsJsonObject("quick_status");return new double[]{fallback(num(q,"sellPrice"),npc),fallback(num(q,"buyPrice"),npc)};}}catch(Exception ignored){}double v=fallback(num(ah,id),npc);return new double[]{v,v};}
 private void load(){try{var o=JsonParser.parseString(Files.readString(cache)).getAsJsonObject();long time=o.get("time").getAsLong();if(System.currentTimeMillis()-time>86400000)return;data=new Snapshot(read(o.getAsJsonObject("instant")),read(o.getAsJsonObject("order")),time);status="Cached prices; refreshing";}catch(Exception ignored){}}
 private Map<String,Double> read(JsonObject o){Map<String,Double> m=new HashMap<>();for(String k:o.keySet())put(m,k,num(o,k));return Map.copyOf(m);}
 private void save(){try{Files.createDirectories(cache.getParent());var o=new JsonObject();var gson=new Gson();o.addProperty("time",data.time());o.add("instant",gson.toJsonTree(data.instant()));o.add("order",gson.toJsonTree(data.order()));Files.writeString(cache,gson.toJson(o));}catch(Exception e){System.err.println(e);}}
}
