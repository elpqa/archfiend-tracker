package archfiend;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.time.Instant;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.scores.DisplaySlot;
public class Tracker implements ClientModInitializer {
 private final Properties life=new Properties(), prices=new Properties();
 private final Properties session=new Properties();
 private final Path root=FabricLoader.getInstance().getConfigDir().resolve("archfiend-tracker");
 private Path dir=root; private String profile="default"; private RollHistory history; private String sessionName="Session"; private String search=""; private boolean historical=false; private boolean updateNotified=false; private boolean autoUpdateChecked=false; private String[] recentLines={};
 private boolean visible=true, compact=false, order=false, board=false, dirty=true;
 private int x=8,y=8,bx=180,by=8,opacity=153,boardOpacity=153,top=5,ticks=0,openDelay=-1;
 private float scale=1,boardScale=1;
 private final Market market=new Market(); private final Properties settings=new Properties();
 
 private boolean viewLifetime=false,hideIdle=false,showRarity=true,milestones=false;
 private int milestoneMillions=10,historyFilter=0,boardPeriod=0; private boolean historyAll=false;
 private static final String[] STAT_KEYS={"rolls","jackpots","deleted","winrate","gain","loss","net","timer","perhour","perroll","streak","bestwin","bestloss","bestjackpot","bestdelete","roi","breakeven","avgwin","avgloss","peak","drawdown","rollrate","risked"};
 private static final String[] STAT_NAMES={"Rolls","Jackpots","Deletes","Win rate","Gain","Loss","Net profit","Active timer","Profit per hour","Profit per roll","Current streak","Longest jackpots","Longest deletes","Best jackpot","Worst delete","ROI","Break-even win rate","Average jackpot","Average delete","Peak profit (session)","Max drawdown (session)","Rolls/hour (session)","Value risked"};
 private static final boolean[] STAT_DEFAULT={true,true,true,true,true,true,true,true,true,true,false,false,false,false,false,false,false,false,false,false,false,false,false};
 private boolean stat(String k,boolean fallback){return bool("stat."+k,fallback);}
 private void flip(String k,boolean fallback){settings.setProperty(k,Boolean.toString(!bool(k,fallback)));dirty=true;}
 private void notifyPlayer(String msg){var mc=Minecraft.getInstance();if(mc.player!=null)mc.player.sendSystemMessage(Component.literal(msg));}

 private Market.Snapshot lastMarket; private String[] mainLines={}, boardLines={}; private int netColor=0xFFFFFFFF;
 private int integer(String k,int d,int min,int max){try{return Math.clamp(Integer.parseInt(settings.getProperty(k)),min,max);}catch(Exception e){return d;}}
 private boolean bool(String k,boolean d){return Boolean.parseBoolean(settings.getProperty(k,Boolean.toString(d)));}
 private void loadSettings(){load(settings,"hud-v6.properties");historical=bool("historical",false);x=integer("x",8,3,10000);y=integer("y",8,3,10000);bx=integer("bx",180,3,10000);by=integer("by",8,3,10000);scale=integer("scale",10,5,20)/10f;boardScale=integer("boardScale",10,5,20)/10f;opacity=integer("opacity",153,0,255);boardOpacity=integer("boardOpacity",153,0,255);top=integer("top",5,1,10);visible=bool("visible",true);compact=bool("compact",false);order=bool("order",false);board=bool("board",false);viewLifetime=bool("viewLifetime",false);boardPeriod=integer("boardPeriod",0,0,2);hideIdle=bool("hideIdle",false);showRarity=bool("showRarity",true);milestones=bool("milestones",false);milestoneMillions=integer("milestoneMillions",10,1,1000);}
 private void saveSettings(){Object[] vals={"historical",historical,"x",x,"y",y,"bx",bx,"by",by,"scale",Math.round(scale*10),"boardScale",Math.round(boardScale*10),"opacity",opacity,"boardOpacity",boardOpacity,"top",top,"visible",visible,"compact",compact,"order",order,"board",board,"viewLifetime",viewLifetime,"boardPeriod",boardPeriod,"hideIdle",hideIdle,"showRarity",showRarity,"milestones",milestones,"milestoneMillions",milestoneMillions};for(int i=0;i<vals.length;i+=2)settings.setProperty(vals[i].toString(),vals[i+1].toString());save(settings,"hud-v6.properties");dirty=true;}
 private boolean lifeDirty=false;
 private long lastSavedActiveSeconds=-1;
 private void loadSession(){
  Properties stored=new Properties();load(stored,"session-v7.properties");
  for(String k:stored.stringPropertyNames())if(Analytics.rollKey(k)||k.startsWith("h.")||k.startsWith("path."))session.setProperty(k,stored.getProperty(k));
  sessionName=stored.getProperty("session.name","Session");
  history.restoreSession(stored);lastSavedActiveSeconds=history.activeSeconds();
 }
 private void saveSession(){
  Properties stored=new Properties();stored.putAll(session);history.storeSession(stored);stored.setProperty("session.name",sessionName);
  save(stored,"session-v7.properties");lastSavedActiveSeconds=history.activeSeconds();
 }
 private boolean resetSession(){
  if(totals(session).rolls()>0)try{archiveSession();}catch(IOException e){notifyPlayer("Session reset cancelled: archive failed: "+e.getMessage());return false;}
  session.clear();session.setProperty("h.version","1");session.setProperty("path.since",Long.toString(System.currentTimeMillis()));history.resetSession();sessionName="Session";saveSession();dirty=true;return true;
 }
 private void archiveSession()throws IOException{Properties a=new Properties();a.putAll(session);history.storeSession(a);a.setProperty("session.name",sessionName);long now=System.currentTimeMillis();a.setProperty("ended",Long.toString(now));Totals t=totals(session);Analytics.put(a,"archive.rolls",t.rolls());Analytics.put(a,"archive.wins",t.wins());Analytics.put(a,"archive.net",t.net());Analytics.put(a,"archive.unknown",t.unknown());a.setProperty("archive.mode",historical?"Recorded":"Live");DataFiles.write(dir.resolve("archive-"+now+".properties"),a);}
 private void flushChecked()throws IOException{saveChecked(life,"lifetime.properties");Properties stored=new Properties();stored.putAll(session);history.storeSession(stored);stored.setProperty("session.name",sessionName);saveChecked(stored,"session-v7.properties");saveSettings();saveChecked(settings,"hud-v6.properties");saveChecked(prices,"prices.properties");}
 private void flush(){save(life,"lifetime.properties");saveSession();saveSettings();}
 private void reloadProfile(){life.clear();session.clear();prices.clear();settings.clear();history=new RollHistory(dir);load(life,"lifetime.properties");load(prices,"prices.properties");for(String k:new ArrayList<>(prices.stringPropertyNames()))prices.putIfAbsent(Market.normalize(k),prices.getProperty(k));loadSettings();loadSession();if(!life.containsKey("h.version")&&Files.isRegularFile(dir.resolve("lifetime.properties")))try{history.backup(true);}catch(IOException e){System.err.println("Migration backup failed: "+e);}
  if(!life.containsKey("h.version"))Analytics.migrate(life,history.allEntries(true));if(!session.containsKey("h.version"))Analytics.migrate(session,history.allEntries(false));Analytics.initBoard(life);if(!session.containsKey("path.since"))Analytics.put(session,"path.since",System.currentTimeMillis());lifeDirty=true;dirty=true;}
 private void selectProfile(String name)throws IOException{if(!DataFiles.safeName(name))throw new IOException("Use letters, numbers, underscores or hyphens (max 48).");if(name.equals(profile))return;flushChecked();Properties selection=new Properties();selection.setProperty("profile",name);DataFiles.write(root.resolve("active-profile.properties"),selection);profile=name;dir=name.equals("default")?root:root.resolve("profiles").resolve(name);reloadProfile();}
 private void restoreBackup(String name)throws IOException{flushChecked();Path safety=DataFiles.restore(dir,name);reloadProfile();notifyPlayer("Restored backup. Previous data saved to "+safety.getFileName());}
 private int say(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource c,String message){c.sendFeedback(Component.literal(message));return 1;}
 private String pct(double v){return Double.isFinite(v)?String.format(Locale.ROOT,"%.2f%%",v):"--";}
 private String valueText(double v){return Double.isFinite(v)?coins(v):"--";}
 private int rarityRank(int c){return switch(c){case 0xFFFF5555->7;case 0xFF55FFFF->6;case 0xFFFF55FF->5;case 0xFFFFAA00->4;case 0xFFAA00AA->3;case 0xFF5555FF->2;case 0xFF55FF55->1;default->0;};}
 private String[] itemRows(){Properties p=viewLifetime?life:session;Map<String,double[]> values=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);for(String k:p.stringPropertyNames())if(Analytics.rollKey(k)){String name=Parser.stack(k.substring(2)).name();double[] v=values.computeIfAbsent(name,n->new double[5]);var a=Analytics.value(p,k,historical,this::price);boolean w=k.startsWith("W:");v[w?0:1]+=a.rolls();v[w?2:3]+=a.sum();v[4]+=a.rolls()-a.priced();}return values.entrySet().stream().sorted((a,b)->{double[] x=a.getValue(),y=b.getValue();return switch(integer("itemSort",0,0,4)){case 1->Double.compare(y[3],x[3]);case 2->Double.compare(y[0]+y[1],x[0]+x[1]);case 3->Double.compare(y[0]/(y[0]+y[1]),x[0]/(x[0]+x[1]));case 4->Integer.compare(rarityRank(market.itemColor(b.getKey())),rarityRank(market.itemColor(a.getKey())));default->Double.compare(y[2]-y[3],x[2]-x[3]);};}).map(e->{double[] v=e.getValue();return e.getKey()+"\t"+signed(v[2]-v[3])+"\t"+((long)v[0])+"W / "+((long)v[1])+"L | "+pct(100*v[0]/(v[0]+v[1]))+" | ROI "+pct(Analytics.roi(v[2],v[3]))+(v[4]>0?" | "+(long)v[4]+" unpriced":"")+" | Current source: "+(prices.containsKey(Market.normalize(e.getKey()))?"Manual":market.source(e.getKey(),order));}).toArray(String[]::new);}
 private List<String> unresolved(){var p=viewLifetime?life:session;return p.stringPropertyNames().stream().filter(Analytics::rollKey).map(k->Parser.stack(k.substring(2)).name()).distinct().filter(k->!Double.isFinite(unitPrice(k))).sorted().toList();}


 private String coins(double v){if(!compact||Math.abs(v)<1000)return String.format(Locale.ROOT,"%,.0f",v);String[] u={"K","M","B","T"};int i=0;v/=1000;while(Math.abs(v)>=999.995&&i<3){v/=1000;i++;}return String.format(Locale.ROOT,"%.2f",v).replaceAll("0+$", "").replaceAll("\\.$", "")+u[i];}
 private String signed(double v){return (v>=0?"+":"-")+coins(Math.abs(v));}
 private void load(Properties p,String name){try(var in=Files.newInputStream(dir.resolve(name))){p.load(in);}catch(IOException ignored){}}
 private void saveChecked(Properties p,String name)throws IOException{Files.createDirectories(dir);Path tmp=dir.resolve(name+".tmp");try(var out=Files.newOutputStream(tmp)){p.store(out,"Archfiend Tracker");}Files.move(tmp,dir.resolve(name),StandardCopyOption.REPLACE_EXISTING);}
 private void save(Properties p,String name){try{saveChecked(p,name);}catch(IOException e){System.err.println("Archfiend Tracker save failed: "+e);}}
 private long count(Properties p,String key){try{return Long.parseLong(p.getProperty(key,"0"));}catch(NumberFormatException e){return 0;}}
 private void add(Properties p,String key){p.setProperty(key,Long.toString(count(p,key)+1));}
 private double price(String item){var stack=Parser.stack(item);return unitPrice(stack.name())*stack.quantity();}
 private double unitPrice(String item){String n=Market.normalize(item);try{String v=prices.getProperty(n);if(v!=null)return Double.parseDouble(v);}catch(NumberFormatException ignored){}var snap=market.snapshot();if(System.currentTimeMillis()-snap.time()>86400000)return Double.NaN;var values=order?snap.order():snap.instant();return values.getOrDefault(Parser.priceKey(n,values.keySet()),Double.NaN);}
 private record Totals(long wins,long losses,long unknown,double gain,double loss) {
  long rolls(){return wins+losses;} double net(){return gain-loss;}
 }
 private Totals totals(Properties p){long w=0,l=0,unknown=0;double gain=0,loss=0;
  for(String k:p.stringPropertyNames()){
   if(!k.startsWith("W:")&&!k.startsWith("L:"))continue;
   long n=count(p,k);if(k.startsWith("W:"))w+=n;else l+=n;
   var v=Analytics.value(p,k,historical,this::price);unknown+=n-v.priced();
   if(k.startsWith("W:"))gain+=v.sum();else loss+=v.sum();
  }
  return new Totals(w,l,unknown,gain,loss);
 }
 private void receive(String msg){var r=Parser.parse(msg);if(r==null)return; // One count per incoming GAME event; chat compaction is display-only.
  double before=totals(session).net();
  String key=(r.win()?"W:":"L:")+r.item();add(session,key);add(life,key);
  double recorded=price(r.item());Analytics.record(session,key,recorded);Analytics.record(life,key,recorded);Analytics.record(life,key,recorded,"hb.");Analytics.updatePath(session,r.win()?recorded:-recorded);
  history.append(r.win(),r.item(),recorded,life);
  if(bool("highNotify",false)&&Double.isFinite(recorded)&&recorded>=integer("highMillions",5,1,1000)*1e6)notifyPlayer("Archfiend high-value "+(r.win()?"jackpot: ":"delete: ")+r.item()+" "+signed(r.win()?recorded:-recorded));
  if(r.win()&&bool("sound",false))Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK,1.0F));
  dirty=true;lifeDirty=true;
  if(milestones){double after=totals(session).net(),threshold=milestoneMillions*1_000_000d;
   long current=(long)(Math.abs(after)/threshold),previous=(long)(Math.abs(before)/threshold);
   if(Math.signum(after)!=Math.signum(before))previous=0;
   if(current>previous&&current>0)notifyPlayer("Archfiend: "+(after>=0?"Profit":"Loss")+" milestone " + signed(after));
  }
 }
 private String mode(boolean lifetime){return lifetime?"Lifetime":"Session";}
 private void setHudPeriod(boolean lifetime){viewLifetime=lifetime;saveSettings();rebuild();}
 private boolean boardLifetime(){return boardPeriod==2||(boardPeriod==0&&viewLifetime);}
 private String boardMode(){return boardPeriod==0?"Follow HUD":mode(boardPeriod==2);}
 // The leaderboard reset is a baseline of lifetime counts, not a deletion of statistics.
 private static final String BOARD_BASE="v7.boardBaseline:";
 private long boardCount(Properties selected,String key){return Math.max(0,count(selected,key)-(selected==life?count(life,BOARD_BASE+key):0));}
 private void resetLifetimeBoard() throws IOException {
  Properties updated=new Properties();updated.putAll(life);
  for(String k:new ArrayList<>(updated.stringPropertyNames()))if(k.startsWith(BOARD_BASE))updated.remove(k);
  for(String k:life.stringPropertyNames())if(k.startsWith("W:")||k.startsWith("L:"))updated.setProperty(BOARD_BASE+k,Long.toString(count(life,k)));
  Analytics.resetBoard(updated);saveChecked(updated,"lifetime.properties");life.clear();life.putAll(updated);
  for(String k:new ArrayList<>(life.stringPropertyNames()))if(k.startsWith(BOARD_BASE)&&!updated.containsKey(k))life.remove(k);
  dirty=true;rebuild();
 }
 private record BestRoll(String item,double coins){}
 private BestRoll bestRoll(Properties p,boolean win){
  String side=win?"W:":"L:";BestRoll best=null;
  for(String k:new TreeSet<>(p.stringPropertyNames()))if(k.startsWith(side)&&count(p,k)>0){
   String name=k.substring(2);var a=Analytics.value(p,k,historical,this::price);double v=a.priced()>0?a.max():Double.NaN;
   if(Double.isFinite(v)&&(best==null||v>best.coins()))best=new BestRoll(name,v);
  }
  return best;
 }
 private String[] lines(Properties p){Totals t=totals(p),active=totals(session);
  if(p==session)netColor=t.net()>0?0xFF55FF55:t.net()<0?0xFFFF5555:0xFFFFFFFF;
  long seconds=history.activeSeconds();
  double perHour=seconds>=30?active.net()*3600d/seconds:Double.NaN;
  double perRoll=t.rolls()>0?t.net()/t.rolls():Double.NaN;
  var best=bestRoll(p,true);var worst=bestRoll(p,false);
  String streak=p==life? (count(life,"v7.streakCount")+ (Boolean.parseBoolean(life.getProperty("v7.streakWin","false"))?" jackpots":" deletes")):
   (history.sessionStreak()+ (history.sessionStreakWin()?" jackpots":" deletes"));
  return new String[]{"Rolls: "+t.rolls(),"Jackpots: "+t.wins(),"Deleted: "+t.losses(),
    String.format(Locale.ROOT,"Win rate: %.2f%%",t.rolls()==0?0:100.0*t.wins()/t.rolls()),
    "Gain: +"+coins(t.gain()),"Loss: -"+coins(t.loss()),"Net: "+(t.unknown()>0?"~":"")+signed(t.net()),
    (p==life?"Session active: ":"Active: ")+RollHistory.time(seconds),
    (p==life?"Session profit/hr: ":"Profit/hr: ")+(Double.isFinite(perHour)?(active.unknown()>0?"~":"")+signed(perHour):"-- (need 30s)"),
    "Profit/roll: "+(Double.isFinite(perRoll)?(t.unknown()>0?"~":"")+signed(perRoll):"--"),
    "Streak: "+streak,
    "Longest jackpots: "+(p==life?RollHistory.lifetimeBest(life,true):history.sessionBestWinStreak()),
    "Longest deletes: "+(p==life?RollHistory.lifetimeBest(life,false):history.sessionBestLossStreak()),
    "Best jackpot: "+(best==null?"none":"+"+coins(best.coins())+" "+best.item()),
    "Worst delete: "+(worst==null?"none":"-"+coins(worst.coins())+" "+worst.item()),
    "ROI: "+(t.unknown()>0?"~":"")+pct(Analytics.roi(t.gain(),t.loss())),"Break-even: "+(t.unknown()>0?"~":"")+pct(Analytics.breakEven(t.gain(),t.loss(),priced(p,true),priced(p,false))),
    "Avg jackpot: "+valueText(priced(p,true)>0?t.gain()/priced(p,true):Double.NaN),"Avg delete: "+valueText(priced(p,false)>0?t.loss()/priced(p,false):Double.NaN),
    "Session peak (v1+): "+(Analytics.n(session,"path.unknown")>0?"~":"")+signed(Analytics.d(session,"path.peak")),"Session drawdown (v1+): "+(Analytics.n(session,"path.unknown")>0?"~":"")+coins(Analytics.d(session,"path.drawdown")),
    "Session rolls/hr: "+valueText(seconds>=30?active.rolls()*3600d/seconds:Double.NaN),"Value risked: "+(t.unknown()>0?"~":"")+coins(t.gain()+t.loss())};
 }
 private long priced(Properties p,boolean w){return p.stringPropertyNames().stream().filter(k->k.startsWith(w?"W:":"L:")).mapToLong(k->Analytics.value(p,k,historical,this::price).priced()).sum();}
 private String[] hudLines(){String[] all=lines(viewLifetime?life:session);var out=new ArrayList<String>();out.add(mode(viewLifetime)+" Statistics");if(historical)out.add("Recorded estimates");if(!profile.equals("default"))out.add("Profile: "+profile);
  for(int i=0;i<all.length;i++)if(stat(STAT_KEYS[i],STAT_DEFAULT[i]))out.add(all[i]);
  return out.toArray(String[]::new);
 }
 private Analytics.Value rankValue(Properties p,String k){if(historical)return p==life?Analytics.boardValue(p,k,boardCount(p,k)):Analytics.value(p,k,true,this::price);long n=boardCount(p,k);double v=price(k.substring(2));return Double.isFinite(v)?new Analytics.Value(n,n,v*n,v):new Analytics.Value(n,0,0,0);}
 private String[] rankings(){
  Properties selected=boardLifetime()?life:session;
  var out=new ArrayList<String>();out.add(mode(boardLifetime())+" Leaderboard");if(historical)out.add("Recorded rankings");
  for(String side:List.of("W:","L:")){
   out.add("Top "+top+(side.equals("W:")?" Jackpots":" Deletes"));
   var keys=selected.stringPropertyNames().stream().filter(k->k.startsWith(side)&&boardCount(selected,k)>0&&rankValue(selected,k).priced()>0).sorted(Comparator.<String>comparingDouble(k->rankValue(selected,k).sum()).reversed().thenComparing(k->k)).toList();
   int i=0;for(String k:keys){long n=boardCount(selected,k);if(n<=0)continue;out.add((++i)+". "+k.substring(2)+(n>1?" ("+n+")":"")+" "+(rankValue(selected,k).priced()<n?"~":"")+coins(rankValue(selected,k).sum()));if(i>=top)break;}
   if(i==0)out.add("No priced rolls");
  }return out.toArray(String[]::new);
 }
 private void rebuild(){if(!dirty&&lastMarket==market.snapshot())return;lastMarket=market.snapshot();mainLines=hudLines();boardLines=rankings();recentLines=recentRows();dirty=false;}
 private String[] recentRows(){var out=new ArrayList<String>();out.add("Recent Rolls");for(var e:history.view(false,0)){if(out.size()>integer("recentCount",5,1,10))break;int age=integer("recentAge",0,0,600);if(age>0&&System.currentTimeMillis()-e.time()>age*1000L)continue;out.add((e.jackpot()?"+ ":"- ")+e.item()+(e.quantity()>1?" x"+e.quantity():"")+" | "+(Double.isFinite(e.coins())?signed(e.jackpot()?e.coins():-e.coins()):"?"));}if(out.size()==1)out.add("No recent rolls");return out.toArray(String[]::new);}
 private void drawRecent(GuiGraphicsExtractor g){rebuild();var f=Minecraft.getInstance().font;int w=panelWidth(recentLines);float sc=integer("recentScale",10,5,20)/10f;g.pose().pushMatrix();g.pose().translate(integer("rx",8,3,10000),integer("ry",180,3,10000));g.pose().scale(sc,sc);g.fill(-5,-5,w-5,panelHeight(recentLines)+5,integer("recentOpacity",153,0,255)<<24);int yy=0;for(String row:recentLines){boolean title=row.equals("Recent Rolls");g.text(f,title?"§l"+row:row,0,yy,title?0xFF55FFFF:row.startsWith("+")?0xFF55FF55:row.startsWith("-")?0xFFFF5555:0xFFFFFFFF,bool("recentShadow",true));if(title){g.fill(0,yy+11,w-10,yy+12,0xFF55FFFF);yy+=5;}yy+=11;}g.pose().popMatrix();}
 private boolean header(String line){return line.startsWith("Top ");}
 private boolean panelTitle(String line){return line.equals("Session Statistics")||line.equals("Lifetime Statistics")||line.equals("Session Leaderboard")||line.equals("Lifetime Leaderboard");}
 private static final int TITLE_HEIGHT=16, REPEAT_COLOR=0xFFAAAAAA;
 private static final java.util.regex.Pattern REPEAT_SUFFIX=java.util.regex.Pattern.compile(" \\(\\d+\\)$");
 private String repeatSuffix(String label){var m=REPEAT_SUFFIX.matcher(label);return m.find()?m.group():"";}
 private String formatted(String line){return line.startsWith("Net:")||header(line)||panelTitle(line)?"§l"+line:line;}
 private int panelWidth(String[] a){int w=0;for(String line:a)w=Math.max(w,Minecraft.getInstance().font.width(formatted(line)));return w+16;}
 private int panelHeight(String[] a){int h=8;for(int i=0;i<a.length;i++)h+=panelTitle(a[i])?TITLE_HEIGHT:header(a[i])?(i<=1?16:20):11;return h;}
 private int colorSetting(String k,int fallback){try{return 0xFF000000|Integer.parseInt(settings.getProperty(k),16);}catch(Exception e){return fallback;}}
 private int mainLineColor(String line){
  if(line.startsWith("Jackpots:")||line.startsWith("Gain:"))return colorSetting("winColor",0xFF55FF55);
  if(line.startsWith("Deleted:")||line.startsWith("Loss:"))return colorSetting("lossColor",0xFFFF5555);
  if(line.startsWith("Net:"))return line.contains("-")?colorSetting("lossColor",0xFFFF5555):line.contains("+")?colorSetting("winColor",0xFF55FF55):0xFFFFFFFF;
  if(line.startsWith("Profit/hr:")||line.startsWith("Session profit/hr:")||line.startsWith("Profit/roll:"))return line.contains("-")?0xFFFF7777:line.contains("+")?0xFF55FFFF:0xFFCCCCCC;
  if(line.startsWith("Streak:"))return 0xFFFFAA00;
  return 0xFFFFFFFF;
 }
 private void draw(GuiGraphicsExtractor g,boolean leaderboard){
  rebuild();String[] a=leaderboard?boardLines:mainLines;float sc=leaderboard?boardScale:scale;
  int w=panelWidth(a);var f=Minecraft.getInstance().font;
  g.pose().pushMatrix();g.pose().translate(leaderboard?bx:x,leaderboard?by:y);g.pose().scale(sc,sc);
  g.fill(-5,-5,w-5,panelHeight(a)-5,(leaderboard?boardOpacity:opacity)<<24);
  int color=0xFFFFFFFF,yy=0;boolean shadow=bool(leaderboard?"boardShadow":"shadow",true);
  for(int i=0;i<a.length;i++){
   String line=a[i];
   if(i==0&&panelTitle(line)){
    int accent=line.startsWith("Lifetime")?colorSetting("lifeColor",0xFFFFD166):colorSetting("sessionColor",0xFF55FFFF);
    String title=formatted(line);
    g.text(f,title,(w-10-f.width(title))/2,yy,accent,shadow);
    g.fill(0,yy+11,w-10,yy+12,accent);
    yy+=TITLE_HEIGHT;continue;
   }
   if(leaderboard&&header(line)){
    color=line.endsWith("Jackpots")?colorSetting("winColor",0xFF55FF55):colorSetting("lossColor",0xFFFF5555);
    if(i>1){g.fill(0,yy,w-10,yy+1,0xFF777777);yy+=4;}
    g.text(f,formatted(line),0,yy,color,shadow);g.fill(0,yy+10,w-10,yy+11,color);yy+=16;continue;
   }
   if(leaderboard&&line.matches("[0-9]+\\. .*")){
    int split=line.lastIndexOf(' ');String amount=line.substring(split+1);
    String label=line.substring(0,split);int dot=label.indexOf(". ");
    String index=label.substring(0,dot+2),name=label.substring(dot+2);
    String repeat=repeatSuffix(name);
    String item=name.substring(0,name.length()-repeat.length());
    int nameX=f.width(index);
    g.text(f,index,0,yy,color,shadow);
    g.text(f,item,nameX,yy,showRarity?market.itemColor(item):color,shadow);
    if(!repeat.isEmpty())g.text(f,repeat,nameX+f.width(item),yy,REPEAT_COLOR,shadow);
    g.text(f,amount,w-10-f.width(amount),yy,color,shadow);
   }else g.text(f,formatted(line),0,yy,leaderboard?color:mainLineColor(line),shadow);
   yy+=11;
  }
  g.pose().popMatrix();
 }
 private int show(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s,Properties p){s.sendFeedback(Component.literal(mode(p==life)+" statistics"));for(String line:lines(p))s.sendFeedback(Component.literal(line));return 1;}
 private int showHistory(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source,int filter){
  var records=history.view(true,filter);source.sendFeedback(Component.literal("Archfiend history (latest 10, UTC):"));
  int n=Math.min(10,records.size());
  for(int i=0;i<n;i++){
   var e=records.get(i);source.sendFeedback(Component.literal(RollHistory.stamp(e.time())+" "+(e.jackpot()?"JACKPOT ":"DELETE ")+e.item()+" x"+e.quantity()+" "+(Double.isFinite(e.coins())?coins(e.coins()):"unpriced")));
  }
  if(n==0)source.sendFeedback(Component.literal("No rolls recorded since v0.7.0."));
  return 1;
 }
 private int export(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  try{source.sendFeedback(Component.literal("Exported history: "+history.exportCsv().toAbsolutePath()));}
  catch(IOException e){source.sendFeedback(Component.literal("CSV export failed: "+e.getMessage()));}return 1;
 }
 private int backup(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  try{save(life,"lifetime.properties");saveSession();saveSettings();source.sendFeedback(Component.literal("Backup: "+history.backup(true).toAbsolutePath()));}
  catch(IOException e){source.sendFeedback(Component.literal("Backup failed: "+e.getMessage()));}return 1;
 }
 public static Screen configScreen(Screen parent){return instance==null?parent:instance.new Config(parent);}
 private static Tracker instance;
 private boolean inSkyblock(Minecraft mc){
  if(mc.player==null)return false;
  var server=mc.getCurrentServer();
  if(server==null||!SkyblockContext.hypixelHost(server.ip))return false;
  var objective=mc.player.connection.scoreboard().getDisplayObjective(DisplaySlot.BY_ID.apply(1));
  return objective!=null&&SkyblockContext.skyblockTitle(objective.getDisplayName().getString());
 }
 @Override public void onInitializeClient(){
  instance=this;
  try{String selected=DataFiles.read(root.resolve("active-profile.properties")).getProperty("profile","default");if(DataFiles.safeName(selected)){profile=selected;dir=selected.equals("default")?root:root.resolve("profiles").resolve(selected);}}catch(IOException ignored){}
  reloadProfile();market.start();
  try{history.backup(false);}catch(IOException e){System.err.println("Archfiend backup failed: "+e);}
  ClientLifecycleEvents.CLIENT_STOPPING.register(mc->{if(lifeDirty)save(life,"lifetime.properties");saveSession();market.stop();});
  ClientTickEvents.END_CLIENT_TICK.register(mc->{boolean skyblock=inSkyblock(mc);market.setActive(skyblock);if(skyblock){history.tick();if(bool("updates",false)&&!autoUpdateChecked){autoUpdateChecked=true;market.checkUpdates();}}else history.pauseActivity();ticks++;
   if(ticks%1200==0)try{flush();history.backup(false);}catch(IOException e){System.err.println("Archfiend backup failed: "+e);}
   if(ticks%20==0){dirty=true;if(skyblock&&bool("updates",false)&&market.updateAvailable()&&!updateNotified&&mc.player!=null){updateNotified=true;notifyPlayer("Archfiend: "+market.updateStatus());}if(Analytics.recover(life,this::price)|Analytics.recover(life,this::price,"hb.")|Analytics.recover(session,this::price))lifeDirty=true;if(lifeDirty||history.activeSeconds()!=lastSavedActiveSeconds)saveSession();if(lifeDirty){save(life,"lifetime.properties");lifeDirty=false;}}
   if(openDelay>=0&&openDelay--==0)mc.gui.setScreen(new Config(null));
  });
  ClientReceiveMessageEvents.GAME.register((message,overlay)->{if(!overlay&&inSkyblock(Minecraft.getInstance()))receive(message.getString());});
  HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,Identifier.fromNamespaceAndPath("archfiend_tracker","hud"),(g,t)->{
   var mc=Minecraft.getInstance();if(!inSkyblock(mc)||mc.gui.screen() instanceof Config||mc.gui.screen() instanceof Editor||mc.gui.screen() instanceof RecentEditor||mc.gui.screen() instanceof PriceEditor)return;
   if(visible&&(!hideIdle||history.recentlyActive()))draw(g,false);
   if(board&&(!hideIdle||history.recentlyActive()))draw(g,true);if(bool("recentHud",false)&&(!hideIdle||history.recentlyActive()))drawRecent(g);
  });
  // Short alias for the settings screen; leave the full command tree unchanged.
  ClientCommandRegistrationCallback.EVENT.register((d,access)->d.register(literal("aft").executes(c->{search="";openDelay=2;return 1;})
   .then(literal("config").executes(c->{search="";openDelay=2;return 1;}))
   .then(literal("help").executes(c->say(c.getSource(),"/aft config, search, profile, profiles, restore, backups, name, color, updates. /archfiend session, lifetime, reset, leaderboard, history, export, price, status, refresh, unpriced, backup, items, position, toggle.")))
   .then(literal("search").then(argument("query",StringArgumentType.greedyString()).executes(c->{search=StringArgumentType.getString(c,"query");openDelay=2;return 1;})))
   .then(literal("profile").then(argument("name",StringArgumentType.word()).executes(c->{try{selectProfile(StringArgumentType.getString(c,"name"));return say(c.getSource(),"Active profile: "+profile);}catch(IOException e){return say(c.getSource(),e.getMessage());}})))
   .then(literal("profiles").executes(c->{try{var names=new ArrayList<String>();names.add("default");if(Files.isDirectory(root.resolve("profiles")))try(var paths=Files.list(root.resolve("profiles"))){paths.filter(Files::isDirectory).forEach(p->names.add(p.getFileName().toString()));}return say(c.getSource(),"Profiles: "+names+" | Active: "+profile);}catch(IOException e){return say(c.getSource(),e.getMessage());}}))
   .then(literal("name").then(argument("name",StringArgumentType.greedyString()).executes(c->{sessionName=StringArgumentType.getString(c,"name");saveSession();return say(c.getSource(),"Session named: "+sessionName);})))
   .then(literal("backups").executes(c->{try{if(!Files.isDirectory(dir.resolve("backups")))return say(c.getSource(),"No backups yet");try(var paths=Files.list(dir.resolve("backups"))){return say(c.getSource(),"Backups: "+paths.filter(Files::isDirectory).map(p->p.getFileName().toString()).sorted().toList());}}catch(IOException e){return say(c.getSource(),e.getMessage());}}))
   .then(literal("restore").then(argument("backup",StringArgumentType.word()).then(literal("confirm").executes(c->{try{restoreBackup(StringArgumentType.getString(c,"backup"));return 1;}catch(IOException e){return say(c.getSource(),e.getMessage());}}))))
   .then(literal("color").then(argument("part",StringArgumentType.word()).then(argument("hex",StringArgumentType.word()).executes(c->{String part=StringArgumentType.getString(c,"part"),hex=StringArgumentType.getString(c,"hex");if(!Set.of("win","loss","session","life").contains(part)||!hex.matches("[0-9A-Fa-f]{6}"))return say(c.getSource(),"Use /aft color win|loss|session|life RRGGBB");settings.setProperty(part+"Color",hex);saveSettings();return 1;}))))
   .then(literal("updates").executes(c->{market.checkUpdates();return say(c.getSource(),market.updateStatus());}))));
  ClientCommandRegistrationCallback.EVENT.register((d,access)->d.register(literal("archfiend").executes(c->{search="";openDelay=2;return 1;})
   .then(literal("config").executes(c->{search="";openDelay=2;return 1;}))
   .then(literal("session").executes(c->{setHudPeriod(false);return show(c.getSource(),session);}))
   .then(literal("lifetime").executes(c->{setHudPeriod(true);return show(c.getSource(),life);}))
   .then(literal("history").executes(c->showHistory(c.getSource(),0))
    .then(literal("jackpots").executes(c->showHistory(c.getSource(),1)))
    .then(literal("deletes").executes(c->showHistory(c.getSource(),2))))
   .then(literal("export").executes(c->export(c.getSource())))
   .then(literal("backup").executes(c->backup(c.getSource())))
   .then(literal("unpriced").executes(c->{for(String k:new TreeSet<>(session.stringPropertyNames()))
    if((k.startsWith("W:")||k.startsWith("L:"))&&!Double.isFinite(price(k.substring(2))))c.getSource().sendFeedback(Component.literal(k+": "+count(session,k)));return 1;}))
   .then(literal("status").executes(c->{c.getSource().sendFeedback(Component.literal(market.status()));return 1;}))
   .then(literal("refresh").executes(c->{market.request();c.getSource().sendFeedback(Component.literal("Price refresh queued"));return 1;}))
   .then(literal("leaderboard").executes(c->{board=!board;saveSettings();return 1;})
    .then(literal("session").executes(c->{boardPeriod=1;saveSettings();c.getSource().sendFeedback(Component.literal("Leaderboard: Session"));return 1;}))
    .then(literal("lifetime").executes(c->{boardPeriod=2;saveSettings();c.getSource().sendFeedback(Component.literal("Leaderboard: Lifetime"));return 1;}))
    .then(literal("follow").executes(c->{boardPeriod=0;saveSettings();c.getSource().sendFeedback(Component.literal("Leaderboard follows HUD"));return 1;}))
    .then(literal("reset").then(literal("lifetime").executes(c->{c.getSource().sendFeedback(Component.literal("Use /archfiend leaderboard reset lifetime confirm to clear only the lifetime leaderboard."));return 1;})
     .then(literal("confirm").executes(c->{try{resetLifetimeBoard();c.getSource().sendFeedback(Component.literal("Lifetime leaderboard reset. Lifetime stats and roll history preserved."));}catch(IOException ex){c.getSource().sendFeedback(Component.literal("Leaderboard reset failed: "+ex.getMessage()));}return 1;})))))
   .then(literal("reset").executes(c->{if(resetSession())c.getSource().sendFeedback(Component.literal("Session archived and reset; lifetime and history preserved"));return 1;}))
   .then(literal("toggle").executes(c->{visible=!visible;saveSettings();return 1;}))
   .then(literal("items").executes(c->{for(String k:new TreeSet<>(session.stringPropertyNames()))if(Analytics.rollKey(k))c.getSource().sendFeedback(Component.literal(k+": "+count(session,k)));return 1;}))
   .then(literal("position").then(argument("x",IntegerArgumentType.integer(3)).then(argument("y",IntegerArgumentType.integer(3)).executes(c->{x=IntegerArgumentType.getInteger(c,"x");y=IntegerArgumentType.getInteger(c,"y");saveSettings();return 1;}))))
   .then(literal("price").then(argument("item",StringArgumentType.string()).then(argument("coins",DoubleArgumentType.doubleArg(0)).executes(c->{prices.setProperty(Market.normalize(StringArgumentType.getString(c,"item")),Double.toString(DoubleArgumentType.getDouble(c,"coins")));save(prices,"prices.properties");Analytics.recover(life,this::price);Analytics.recover(life,this::price,"hb.");Analytics.recover(session,this::price);lifeDirty=true;dirty=true;c.getSource().sendFeedback(Component.literal("Manual price saved"));return 1;}))))));
 }

 private final class Config extends Screen {
  int tab=0,offset=0; private int cachedArchiveTick=-100;private String[][] cachedArchives; boolean sliding=false,confirmBoardReset=false,confirmDefaults=false; private net.minecraft.client.gui.components.EditBox searchBox; final Screen parent;
  Config(Screen parent){super(Component.literal("Archfiend settings"));this.parent=parent;}
  @Override public boolean isPauseScreen(){return false;}
  @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float t){}
  int left(){int panel=Math.min(width-16,Math.max(320,Math.min(560,(int)(width*0.65))));return (width-panel)/2;}
  int right(){return width-left();}int topY(){return Math.max(8,height/12);}int bottom(){return height-topY();}
  int side(){return left()+Math.min(112,(right()-left())/4);}int start(){return topY()+85;}
  int modeButtonWidth(){return Math.min(78,(right()-left()-24)/2);}
  int modeButtonX(boolean lifetime){return (left()+right())/2+(lifetime?2:-modeButtonWidth()-2);}
  int modeButtonY(){return topY()+31;}
  boolean modeHit(MouseButtonEvent e,boolean lifetime){int x=modeButtonX(lifetime),y=modeButtonY();return e.x()>=x&&e.x()<x+modeButtonWidth()&&e.y()>=y&&e.y()<y+20;}
  void drawModeButton(GuiGraphicsExtractor g,boolean lifetime){var f=Minecraft.getInstance().font;int x=modeButtonX(lifetime),y=modeButtonY(),w=modeButtonWidth();boolean selected=viewLifetime==lifetime;g.fill(x,y,x+w,y+20,selected?0xFF285C38:0xFF454550);String label=mode(lifetime);g.text(f,label,x+(w-f.width(label))/2,y+6,selected?0xFF77FF99:0xFFFFFFFF,true);}
  int rh(){return 44;}int capacity(){return Math.max(1,(bottom()-start()-20)/rh());}
  String on(boolean value){return value?"ON":"OFF";}
  String[][] rawRows(){return switch(tab){
   case 0 -> new String[][]{
    {"Enable HUD",on(visible),"Show the tracker overlay."},
    {"HUD position","Edit","Drag or resize the overlay."},
    {"Compact prices",on(compact),"Use K, M and B for values."},
    {"Background opacity",Math.round(opacity*100f/255)+"%","Drag to adjust darkness."},
    {"Reset HUD position","Reset","Restore original layout."},
    {"HUD period",mode(viewLifetime),"Switch session / lifetime totals."},
    {"Hide when idle",on(hideIdle),"Hide after 2 minutes without a roll."},
    {"Text shadow",on(bool("shadow",true)),"Toggle HUD text shadow."},
    {"Recent rolls HUD",on(bool("recentHud",false)),"Separate overlay showing recent session rolls."},
    {"Recent rolls position","Edit","Drag, scroll to scale, right click opacity."},
    {"Recent entries",Integer.toString(integer("recentCount",5,1,10)),"Cycle 1 to 10."},
    {"Recent timeout",integer("recentAge",0,0,600)+"s","0 keeps entries visible; cycle timeout."},
    {"Recent text shadow",on(bool("recentShadow",true)),"Toggle recent-roll text shadow."}
   };
   case 1 -> new String[][]{
    {"Bazaar pricing",order?"Sell order":"Instant sell","Choose price valuation method."},
    {"Market prices","Refresh","Request updated market prices."},
    {"Market status","View",market.status()},
    {"Valuation",historical?"Recorded":"Live","Recorded estimates vs live prices; ~ means incomplete."},
    {"Cache age","View",market.age()},
    {"Unpriced manager","Open","View unresolved items and enter manual prices."}
   };
   case 2 -> new String[][]{
    {"Enable leaderboard",on(board),"Show jackpots and deletes."},
    {"Top entries",Integer.toString(top),"Cycle from 1 to 10."},
    {"Leaderboard position","Edit","Drag or resize leaderboard."},
    {"Reset position","Reset","Restore leaderboard layout."},
    {"Item rarity colours",on(showRarity),"Colours from Hypixel's item catalogue."},
    {"Leaderboard period",boardMode(),"Follow HUD or choose a separate period."},
    {"Reset lifetime leaderboard",confirmBoardReset?"Confirm":"Reset","Start fresh rankings; keep lifetime totals and history."},
    {"Leaderboard text shadow",on(bool("boardShadow",true)),"Toggle leaderboard text shadow."}
   };
   case 3 -> {
    String[][] a=new String[STAT_NAMES.length][3];
    for(int i=0;i<a.length;i++){a[i][0]=STAT_NAMES[i];a[i][1]=on(stat(STAT_KEYS[i],STAT_DEFAULT[i]));a[i][2]=i==13||i==14?"Largest single tracked roll in selected valuation mode.":i==19||i==20?"Recorded path since upgrading to v1.0; excludes missing prices.":"Show this statistic in the HUD.";}
    yield a;
   }
   case 4 -> {
    var entries=history.view(historyAll,historyFilter);
    int n=Math.min(50,entries.size());String[][] a=new String[n+3][3];
    a[0]=new String[]{"History period",historyAll?"Lifetime":"Session","Filter history only; HUD mode is above."};
    a[1]=new String[]{"Filter",new String[]{"All","Jackpots","Deletes"}[historyFilter],"Filter events by outcome."};
    a[2]=new String[]{"Export CSV","Export","Export all recorded rolls."};
    for(int i=0;i<n;i++){
     var e=entries.get(i);String qty=e.quantity()>1?" x"+e.quantity():"";
     a[i+3]=new String[]{(e.jackpot()?"+ ":"- ")+e.item()+qty,
       Double.isFinite(e.coins())?coins(e.coins()):"?",
       RollHistory.stamp(e.time())+" UTC | "+(e.jackpot()?"Jackpot":"Delete")};
    }
    yield a;
   }
   case 5 -> new String[][]{
    {"Profit milestones",on(milestones),"Notify when net passes a threshold."},
    {"Milestone amount",milestoneMillions+"M","Cycle 1, 5, 10, 25, 50, 100M."},
    {"Create backup","Backup","Save a copy of statistics and settings."},
    {"Lifetime streak record",Integer.toString(RollHistory.lifetimeBest(life,true)),"Longest jackpot streak since v0.7.0."},
    {"Lifetime delete streak",Integer.toString(RollHistory.lifetimeBest(life,false)),"Longest delete streak since v0.7.0."},
    {"Jackpot sound",on(bool("sound",false)),"Play a local sound on jackpots."},
    {"High-value alerts",on(bool("highNotify",false)),"Notify on high-value rolls."},
    {"Alert threshold",integer("highMillions",5,1,1000)+"M","Cycle alert threshold."},
    {"Reset settings",confirmDefaults?"Confirm":"Reset","Restore defaults; preserve data and prices."},
    {"Update checks",on(bool("updates",false)),market.updateStatus()},
    {"Active profile",profile,"Use /aft profile NAME to switch; default is existing data."},
    {"Restore backup","Help","Use /aft backups and /aft restore NAME confirm."}
   };
   case 6 -> {var items=itemRows();String[][] a=new String[items.length+1][3];a[0]=new String[]{"Sort items",new String[]{"Profit","Loss","Rolls","Win rate","Rarity"}[integer("itemSort",0,0,4)],"Search item names above; click an item for details."};for(int i=0;i<items.length;i++)a[i+1]=items[i].split("\t",3);yield a;}
   case 7 -> {if(cachedArchives!=null&&ticks-cachedArchiveTick<20)yield cachedArchives;var files=DataFiles.archives(dir);var a=new ArrayList<String[]>();a.add(new String[]{"Current session",sessionName,"/aft name NAME; /archfiend reset archives it."});for(Path file:files)try{var p=DataFiles.read(file);a.add(new String[]{p.getProperty("session.name","Session"),signed(Analytics.d(p,"archive.net")),Instant.ofEpochMilli(Analytics.n(p,"ended")).toString()+" | "+Analytics.n(p,"archive.rolls")+" rolls | "+pct(100d*Analytics.n(p,"archive.wins")/Math.max(1,Analytics.n(p,"archive.rolls")))+" | "+p.getProperty("archive.mode","")+(Analytics.n(p,"archive.unknown")>0?" partial":"")});}catch(IOException ignored){}cachedArchives=a.toArray(String[][]::new);cachedArchiveTick=ticks;yield cachedArchives;}
   default -> {var a=new ArrayList<String[]>();for(String item:unresolved())a.add(new String[]{item,"Set price","Click to open manual price editor."});if(a.isEmpty())a.add(new String[]{"No unresolved market items","OK","Historical-only missing values may still exist."});yield a.toArray(String[][]::new);}
  };}
  int[] filtered(String[][] all){return java.util.stream.IntStream.range(0,all.length).filter(i->search.isBlank()||String.join(" ",all[i]).toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))).toArray();}
  String[][] rows(){String[][] raw=rawRows();return Arrays.stream(filtered(raw)).mapToObj(i->raw[i]).toArray(String[][]::new);}
  @Override protected void init(){searchBox=new net.minecraft.client.gui.components.EditBox(Minecraft.getInstance().font,side()+6,topY()+55,right()-side()-12,20,Component.literal("Search settings"));searchBox.setMaxLength(100);searchBox.setHint(Component.literal("Search this category"));searchBox.setValue(search);searchBox.setResponder(v->{search=v;offset=0;});addRenderableWidget(searchBox);}
  @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float t){
   var f=Minecraft.getInstance().font;int l=left(),r=right(),y=topY(),b=bottom(),side=side();
   g.fill(l-2,y-2,r+2,b+2,0xFF555560);g.fill(l,y,r,b,0xFF17171D);
   g.fill(l+4,y+4,r-4,y+26,0xFF25252E);
   String title="Archfiend Tracker | Settings";g.text(f,title,(l+r-f.width(title))/2,y+11,0xFF77FF99,true);
   drawModeButton(g,false);drawModeButton(g,true);
   g.fill(l+5,start()-6,side,b-5,0xFF202028);
   String[] tabs={"Display","Pricing","Leaderboard","Statistics","History","Advanced","Items","Sessions","Unpriced"};
   for(int i=0;i<tabs.length;i++){
    int yy=start()+i*17;g.fill(l+9,yy,side-4,yy+15,i==tab?0xFF41414F:0xFF282830);
    g.text(f,tabs[i],l+13,yy+3,i==tab?0xFF77FF99:0xFFFFFFFF,true);
   }
   String[][] raw=rawRows();int[] indices=filtered(raw);String[][] rows=Arrays.stream(indices).mapToObj(i->raw[i]).toArray(String[][]::new);int x=side+6;
   for(int i=offset;i<Math.min(rows.length,offset+capacity());i++){
    int yy=start()+(i-offset)*rh();g.fill(x,yy,r-6,yy+rh()-4,0xFF282830);
    String titleRow=rows[i][0];int limit=Math.max(45,(r-6-x)/2-14);
    while(f.width(titleRow)>limit&&titleRow.length()>3)titleRow=titleRow.substring(0,titleRow.length()-2)+"…";
    g.text(f,titleRow,x+6,yy+5,0xFFFFFFFF,true);
    String v=rows[i][1];int split=x+(r-6-x)/2;int end=r-12;int control=Math.min(split-5,x+100);
    if(tab==0&&indices[i]==3){g.fill(x+6,yy+23,control,yy+29,0xFF101014);
     int knob=x+6+Math.round((control-x-6)*opacity/255f);g.fill(knob-2,yy+20,knob+2,yy+32,0xFF77FF99);
     g.text(f,v,control+4,yy+22,0xFFFFFFFF,true);
    }else{
     int bw=Math.min(split-x-10,Math.max(44,f.width(v)+12));
     g.fill(x+6,yy+18,x+6+bw,yy+34,v.equals("ON")?0xFF285C38:v.equals("OFF")?0xFF603333:0xFF454550);
     g.text(f,v,x+9,yy+22,0xFFFFFFFF,true);
    }
    String desc=rows[i][2];int pos=0;
    for(int j=0;j<3&&pos<desc.length();j++){
     int e=pos;while(e<desc.length()&&f.width(desc.substring(pos,e+1))<=end-split)e++;
     if(e==pos)break;g.text(f,desc.substring(pos,e),split,yy+5+j*10,0xFFBBBBBB,false);pos=e;
    }
   }
   g.text(f,"Esc: save & close | Scroll: more",side+8,b-13,0xFFAAAAAA,true);super.extractRenderState(g,mx,my,t);
  }
  void slider(double mx){int x=side()+6,control=Math.min(x+(right()-6-x)/2-5,x+100);
   opacity=Math.clamp((int)Math.round(255*(mx-x-6)/Math.max(1,control-x-6)),0,255);dirty=true;}
  @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){
   if(e.button()!=0)return false;
   if(e.y()>=topY()+55&&e.y()<topY()+75)return super.mouseClicked(e,dbl);
   if(modeHit(e,false)){setHudPeriod(false);return true;}
   if(modeHit(e,true)){setHudPeriod(true);return true;}
   if(e.y()<start()||e.y()>=bottom()-20||e.x()<left()||e.x()>right())return false;
   if(e.x()<side()){
    int i=(int)(e.y()-start())/17;if(i<9){tab=i;offset=0;confirmBoardReset=false;confirmDefaults=false;}return true;
   }
   int row=offset+(int)(e.y()-start())/rh();int[] filtered=filtered(rawRows());if(row>=filtered.length||row>=offset+capacity())return false;int i=filtered[row];
   if(tab!=2||i!=6)confirmBoardReset=false;if(tab!=5||i!=8)confirmDefaults=false;
   switch(tab){
    case 0 -> {switch(i){
     case 0 -> visible=!visible;
     case 1 -> {Minecraft.getInstance().gui.setScreen(new Editor(false,parent));return true;}
     case 2 -> compact=!compact;
     case 3 -> {sliding=true;slider(e.x());}
     case 4 -> {x=y=8;scale=1;}
     case 5 -> {setHudPeriod(!viewLifetime);return true;}
     case 6 -> hideIdle=!hideIdle;
     case 7 -> flip("shadow",true);
     case 8 -> flip("recentHud",false);
     case 9 -> {Minecraft.getInstance().gui.setScreen(new RecentEditor(parent));return true;}
     case 10 -> settings.setProperty("recentCount",Integer.toString(integer("recentCount",5,1,10)%10+1));
     case 11 -> settings.setProperty("recentAge",Integer.toString((integer("recentAge",0,0,600)+30)%330));
     case 12 -> flip("recentShadow",true);
    }}
    case 1 -> {if(i==0)order=!order;else if(i==1)market.request();else if(i==2||i==4)notifyPlayer(market.status()+" | "+market.age());else if(i==3)historical=!historical;else if(i==5){tab=8;offset=0;}}
    case 2 -> {switch(i){
     case 0 -> board=!board;
     case 1 -> top=top%10+1;
     case 2 -> {Minecraft.getInstance().gui.setScreen(new Editor(true,parent));return true;}
     case 3 -> {bx=180;by=8;boardScale=1;}
     case 4 -> showRarity=!showRarity;
     case 5 -> boardPeriod=(boardPeriod+1)%3;
     case 6 -> {if(!confirmBoardReset){confirmBoardReset=true;return true;}
      confirmBoardReset=false;try{resetLifetimeBoard();notifyPlayer("Lifetime leaderboard reset; statistics preserved.");}catch(IOException ex){notifyPlayer("Leaderboard reset failed: "+ex.getMessage());}return true;}
     case 7 -> flip("boardShadow",true);
    }}
    case 3 -> {if(i<STAT_KEYS.length)flip("stat."+STAT_KEYS[i],STAT_DEFAULT[i]);}
    case 4 -> {switch(i){
     case 0 -> {historyAll=!historyAll;offset=0;}
     case 1 -> {historyFilter=(historyFilter+1)%3;offset=0;}
     case 2 -> {try{notifyPlayer("Exported CSV: "+history.exportCsv().toAbsolutePath());}
      catch(IOException ex){notifyPlayer("Export failed: "+ex.getMessage());}}
    }}
    case 5 -> {switch(i){
     case 0 -> milestones=!milestones;
     case 1 -> {int[] choices={1,5,10,25,50,100};int k=0;while(k<choices.length&&choices[k]<=milestoneMillions)k++;milestoneMillions=choices[k%choices.length];}
     case 2 -> {try{save(life,"lifetime.properties");saveSession();saveSettings();notifyPlayer("Backup: "+history.backup(true).toAbsolutePath());}
      catch(IOException ex){notifyPlayer("Backup failed: "+ex.getMessage());}}
     case 5 -> flip("sound",false);
     case 6 -> flip("highNotify",false);
     case 7 -> settings.setProperty("highMillions",Integer.toString(integer("highMillions",5,1,1000)%100+5));
     case 8 -> {if(!confirmDefaults){confirmDefaults=true;return true;}confirmDefaults=false;settings.clear();visible=true;compact=order=board=viewLifetime=hideIdle=milestones=historical=false;showRarity=true;x=y=by=8;bx=180;opacity=boardOpacity=153;scale=boardScale=1;top=5;boardPeriod=0;milestoneMillions=10;}
     case 9 -> {flip("updates",false);if(bool("updates",false))market.checkUpdates();}
     case 10 -> notifyPlayer("Use /aft profile NAME or /aft profile default");
     case 11 -> notifyPlayer("Use /aft backups then /aft restore NAME confirm");
    }}
    case 6 -> {if(i==0)settings.setProperty("itemSort",Integer.toString((integer("itemSort",0,0,4)+1)%5));else {String[] item=rawRows()[i];notifyPlayer(item[0]+" | Net "+item[1]+" | "+item[2]);}}
    case 7 -> {var files=DataFiles.archives(dir);if(i>0&&i<=files.size())try{Properties a=DataFiles.read(files.get(i-1));notifyPlayer("Archived "+a.getProperty("session.name","Session")+" | "+Analytics.n(a,"archive.rolls")+" rolls | net "+signed(Analytics.d(a,"archive.net"))+" | active "+RollHistory.time(Analytics.n(a,"session.activeNanos")/1000000000L)+" | "+a.getProperty("archive.mode","Live"));}catch(IOException ex){notifyPlayer(ex.getMessage());}}
    case 8 -> {var list=unresolved();if(i<list.size()){Minecraft.getInstance().gui.setScreen(new PriceEditor(parent,list.get(i)));return true;}}
   }
   saveSettings();return true;
  }
  @Override public boolean mouseDragged(MouseButtonEvent e,double a,double b){if(!sliding)return false;slider(e.x());return true;}
  @Override public boolean mouseReleased(MouseButtonEvent e){if(!sliding)return false;sliding=false;saveSettings();return true;}
  @Override public boolean mouseScrolled(double mx,double my,double a,double b){offset=Math.clamp(offset+(b<0?1:-1),0,Math.max(0,rows().length-capacity()));return true;}
  @Override public void onClose(){saveSettings();Minecraft.getInstance().gui.setScreen(parent);}
 }
 private final class PriceEditor extends Screen {
  final Screen parent;final String item;net.minecraft.client.gui.components.EditBox input;
  PriceEditor(Screen parent,String item){super(Component.literal("Manual price"));this.parent=parent;this.item=item;}
  @Override protected void init(){input=new net.minecraft.client.gui.components.EditBox(Minecraft.getInstance().font,width/2-80,height/2,160,20,Component.literal("Coins per item"));addRenderableWidget(input);}
  @Override public boolean isPauseScreen(){return false;}
  @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float t){var f=Minecraft.getInstance().font;g.fill(width/2-120,height/2-45,width/2+120,height/2+65,0xFF202028);g.text(f,item,width/2-110,height/2-34,0xFFFFFFFF,true);g.text(f,"Enter coins per item",width/2-80,height/2-15,0xFFFFFFFF,true);g.fill(width/2-40,height/2+28,width/2+40,height/2+48,0xFF285C38);g.text(f,"Save",width/2-12,height/2+34,0xFFFFFFFF,true);super.extractRenderState(g,mx,my,t);}
  @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){if(e.button()==0&&e.x()>=width/2-40&&e.x()<=width/2+40&&e.y()>=height/2+28&&e.y()<=height/2+48){try{double v=Double.parseDouble(input.getValue().replace(",",""));if(!Double.isFinite(v)||v<0)throw new NumberFormatException();prices.setProperty(Market.normalize(item),Double.toString(v));save(prices,"prices.properties");Analytics.recover(life,Tracker.this::price);Analytics.recover(life,Tracker.this::price,"hb.");Analytics.recover(session,Tracker.this::price);lifeDirty=dirty=true;onClose();}catch(NumberFormatException ex){notifyPlayer("Enter a valid non-negative price");}return true;}return super.mouseClicked(e,dbl);}
  @Override public void onClose(){Minecraft.getInstance().gui.setScreen(new Config(parent));}
 }
 private final class RecentEditor extends Screen {
  final Screen parent;boolean dragging;double dx,dy;
  RecentEditor(Screen parent){super(Component.literal("Recent rolls editor"));this.parent=parent;}
  int px(){return integer("rx",8,3,10000);}int py(){return integer("ry",180,3,10000);}float sc(){return integer("recentScale",10,5,20)/10f;}
  void set(String k,int v){settings.setProperty(k,Integer.toString(v));}
  void move(int xx,int yy){rebuild();set("rx",Math.max(3,Math.min(xx,width-(int)(panelWidth(recentLines)*sc())-3)));set("ry",Math.max(3,Math.min(yy,height-(int)(panelHeight(recentLines)*sc())-3)));}
  boolean hit(double xx,double yy){return xx>=px()-5*sc()&&xx<=px()+panelWidth(recentLines)*sc()&&yy>=py()-5*sc()&&yy<=py()+panelHeight(recentLines)*sc()+10;}
  @Override public boolean isPauseScreen(){return false;}
  @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float t){}
  @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float t){move(px(),py());drawRecent(g);g.text(Minecraft.getInstance().font,"Drag | Scroll: scale | Right click: opacity | Esc: save",8,height-12,0xFFFFFFFF,true);}
  @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){if(!hit(e.x(),e.y()))return false;if(e.button()==0){dragging=true;dx=e.x()-px();dy=e.y()-py();return true;}if(e.button()==1){set("recentOpacity",(integer("recentOpacity",153,0,255)+51)%306);saveSettings();return true;}return false;}
  @Override public boolean mouseDragged(MouseButtonEvent e,double a,double b){if(!dragging)return false;move((int)(e.x()-dx),(int)(e.y()-dy));return true;}
  @Override public boolean mouseReleased(MouseButtonEvent e){if(!dragging)return false;dragging=false;saveSettings();return true;}
  @Override public boolean mouseScrolled(double mx,double my,double a,double b){if(!hit(mx,my)||b==0)return false;set("recentScale",Math.clamp(integer("recentScale",10,5,20)+(b>0?1:-1),5,20));saveSettings();return true;}
  @Override public void onClose(){saveSettings();Minecraft.getInstance().gui.setScreen(new Config(parent));}
 }
 private final class Editor extends Screen {
  final boolean b;final Screen returnParent;boolean dragging;double dx,dy;
  Editor(boolean b,Screen returnParent){super(Component.literal("HUD editor"));this.b=b;this.returnParent=returnParent;}
  @Override public boolean isPauseScreen(){return false;}
  @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float t){}
  int px(){return b?bx:x;}int py(){return b?by:y;}float sc(){return b?boardScale:scale;}String[] rows(){rebuild();return b?boardLines:mainLines;}
  void move(int xx,int yy){xx=Math.max(3,Math.min(xx,width-(int)(panelWidth(rows())*sc())-3));yy=Math.max(3,Math.min(yy,height-(int)(panelHeight(rows())*sc())-3));if(b){bx=xx;by=yy;}else{x=xx;y=yy;}}
  boolean hit(double mx,double my){return mx>=px()-5*sc()&&mx<=px()+panelWidth(rows())*sc()&&my>=py()-5*sc()&&my<=py()+panelHeight(rows())*sc();}
  @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float t){move(px(),py());draw(g,b);g.text(Minecraft.getInstance().font,"Drag | Scroll: resize | Right click: opacity | Esc: save",8,height-12,0xFFFFFFFF,true);}
  @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){if(!hit(e.x(),e.y()))return false;if(e.button()==0){dragging=true;dx=e.x()-px();dy=e.y()-py();return true;}if(e.button()==1){if(b)boardOpacity=(boardOpacity+51)%306;else opacity=(opacity+51)%306;saveSettings();return true;}return false;}
  @Override public boolean mouseDragged(MouseButtonEvent e,double a,double c){if(!dragging)return false;move((int)(e.x()-dx),(int)(e.y()-dy));return true;}
  @Override public boolean mouseReleased(MouseButtonEvent e){if(!dragging)return false;dragging=false;saveSettings();return true;}
  @Override public boolean mouseScrolled(double mx,double my,double a,double c){if(!hit(mx,my)||c==0)return false;float v=Math.clamp(Math.round(sc()*10)+(c>0?1:-1),5,20)/10f;if(b)boardScale=v;else scale=v;move(px(),py());saveSettings();return true;}
  @Override public void onClose(){saveSettings();Minecraft.getInstance().gui.setScreen(new Config(returnParent));}
 }
}
