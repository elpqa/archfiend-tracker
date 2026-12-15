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
public class Tracker implements ClientModInitializer {
 private final Properties life=new Properties(), prices=new Properties();
 private final Properties session=new Properties();
 private final Path dir=FabricLoader.getInstance().getConfigDir().resolve("archfiend-tracker");
 private boolean visible=true, compact=false, order=false, board=false, dirty=true;
 private int x=8,y=8,bx=180,by=8,opacity=153,boardOpacity=153,top=5,ticks=0,openDelay=-1;
 private float scale=1,boardScale=1;
 private final Market market=new Market(); private final Properties settings=new Properties();
 private final RollHistory history=new RollHistory(dir);
 private boolean viewLifetime=false,hideIdle=false,showRarity=true,milestones=false;
 private int milestoneMillions=10,historyFilter=0,boardPeriod=0; private boolean historyAll=false;
 private static final String[] STAT_KEYS={"rolls","jackpots","deleted","winrate","gain","loss","net","timer","perhour","perroll","streak","bestwin","bestloss","bestjackpot","bestdelete"};
 private static final String[] STAT_NAMES={"Rolls","Jackpots","Deletes","Win rate","Gain","Loss","Net profit","Active timer","Profit per hour","Profit per roll","Current streak","Longest jackpots","Longest deletes","Best jackpot","Worst delete"};
 private static final boolean[] STAT_DEFAULT={true,true,true,true,true,true,true,true,true,true,false,false,false,false,false};
 private boolean stat(String k,boolean fallback){return bool("stat."+k,fallback);}
 private void flip(String k,boolean fallback){settings.setProperty(k,Boolean.toString(!bool(k,fallback)));dirty=true;}
 private void notifyPlayer(String msg){var mc=Minecraft.getInstance();if(mc.player!=null)mc.player.sendSystemMessage(Component.literal(msg));}

 private Market.Snapshot lastMarket; private String[] mainLines={}, boardLines={}; private int netColor=0xFFFFFFFF;
 private int integer(String k,int d,int min,int max){try{return Math.clamp(Integer.parseInt(settings.getProperty(k)),min,max);}catch(Exception e){return d;}}
 private boolean bool(String k,boolean d){return Boolean.parseBoolean(settings.getProperty(k,Boolean.toString(d)));}
 private void loadSettings(){load(settings,"hud-v6.properties");x=integer("x",8,3,10000);y=integer("y",8,3,10000);bx=integer("bx",180,3,10000);by=integer("by",8,3,10000);scale=integer("scale",10,5,20)/10f;boardScale=integer("boardScale",10,5,20)/10f;opacity=integer("opacity",153,0,255);boardOpacity=integer("boardOpacity",153,0,255);top=integer("top",5,1,10);visible=bool("visible",true);compact=bool("compact",false);order=bool("order",false);board=bool("board",false);viewLifetime=bool("viewLifetime",false);boardPeriod=integer("boardPeriod",0,0,2);hideIdle=bool("hideIdle",false);showRarity=bool("showRarity",true);milestones=bool("milestones",false);milestoneMillions=integer("milestoneMillions",10,1,1000);}
 private void saveSettings(){Object[] vals={"x",x,"y",y,"bx",bx,"by",by,"scale",Math.round(scale*10),"boardScale",Math.round(boardScale*10),"opacity",opacity,"boardOpacity",boardOpacity,"top",top,"visible",visible,"compact",compact,"order",order,"board",board,"viewLifetime",viewLifetime,"boardPeriod",boardPeriod,"hideIdle",hideIdle,"showRarity",showRarity,"milestones",milestones,"milestoneMillions",milestoneMillions};for(int i=0;i<vals.length;i+=2)settings.setProperty(vals[i].toString(),vals[i+1].toString());save(settings,"hud-v6.properties");dirty=true;}
 private boolean lifeDirty=false;
 private long lastSavedActiveSeconds=-1;
 private void loadSession(){
  Properties stored=new Properties();load(stored,"session-v7.properties");
  for(String k:stored.stringPropertyNames())if(k.startsWith("W:")||k.startsWith("L:"))session.setProperty(k,stored.getProperty(k));
  history.restoreSession(stored);lastSavedActiveSeconds=history.activeSeconds();
 }
 private void saveSession(){
  Properties stored=new Properties();stored.putAll(session);history.storeSession(stored);
  save(stored,"session-v7.properties");lastSavedActiveSeconds=history.activeSeconds();
 }
 private void resetSession(){session.clear();history.resetSession();saveSession();dirty=true;}

 private String coins(double v){if(!compact||Math.abs(v)<1000)return String.format(Locale.ROOT,"%,.0f",v);String[] u={"K","M","B","T"};int i=0;v/=1000;while(Math.abs(v)>=999.995&&i<3){v/=1000;i++;}return String.format(Locale.ROOT,"%.2f",v).replaceAll("0+$", "").replaceAll("\\.$", "")+u[i];}
 private String signed(double v){return (v>=0?"+":"-")+coins(Math.abs(v));}
 private void load(Properties p,String name){try(var in=Files.newInputStream(dir.resolve(name))){p.load(in);}catch(IOException ignored){}}
 private void saveChecked(Properties p,String name)throws IOException{Files.createDirectories(dir);Path tmp=dir.resolve(name+".tmp");try(var out=Files.newOutputStream(tmp)){p.store(out,"Archfiend Tracker");}Files.move(tmp,dir.resolve(name),StandardCopyOption.REPLACE_EXISTING);}
 private void save(Properties p,String name){try{saveChecked(p,name);}catch(IOException e){System.err.println("Archfiend Tracker save failed: "+e);}}
 private long count(Properties p,String key){try{return Long.parseLong(p.getProperty(key,"0"));}catch(NumberFormatException e){return 0;}}
 private void add(Properties p,String key){p.setProperty(key,Long.toString(count(p,key)+1));}
 private double price(String item){var stack=Parser.stack(item);return unitPrice(stack.name())*stack.quantity();}
 private double unitPrice(String item){String n=Market.normalize(item);try{String v=prices.getProperty(n);if(v!=null)return Double.parseDouble(v);}catch(NumberFormatException ignored){}var snap=market.snapshot();if(System.currentTimeMillis()-snap.time()>86400000)return Double.NaN;return (order?snap.order():snap.instant()).getOrDefault(n,Double.NaN);}
 private record Totals(long wins,long losses,long unknown,double gain,double loss) {
  long rolls(){return wins+losses;} double net(){return gain-loss;}
 }
 private Totals totals(Properties p){long w=0,l=0,unknown=0;double gain=0,loss=0;
  for(String k:p.stringPropertyNames()){
   if(!k.startsWith("W:")&&!k.startsWith("L:"))continue;
   long n=count(p,k);if(k.startsWith("W:"))w+=n;else l+=n;
   double v=price(k.substring(2));if(!Double.isFinite(v)){unknown+=n;continue;}
   if(k.startsWith("W:"))gain+=v*n;else loss+=v*n;
  }
  return new Totals(w,l,unknown,gain,loss);
 }
 private void receive(String msg){var r=Parser.parse(msg);if(r==null||history.isDuplicate(msg))return;
  double before=totals(session).net();
  String key=(r.win()?"W:":"L:")+r.item();add(session,key);add(life,key);
  history.append(r.win(),r.item(),price(r.item()),life);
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
  saveChecked(updated,"lifetime.properties");life.putAll(updated);
  for(String k:new ArrayList<>(life.stringPropertyNames()))if(k.startsWith(BOARD_BASE)&&!updated.containsKey(k))life.remove(k);
  dirty=true;rebuild();
 }
 private record BestRoll(String item,double coins){}
 private BestRoll bestRoll(Properties p,boolean win){
  String side=win?"W:":"L:";BestRoll best=null;
  for(String k:new TreeSet<>(p.stringPropertyNames()))if(k.startsWith(side)&&count(p,k)>0){
   String name=k.substring(2);double v=price(name);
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
    "Worst delete: "+(worst==null?"none":"-"+coins(worst.coins())+" "+worst.item())};
 }
 private String[] hudLines(){String[] all=lines(viewLifetime?life:session);var out=new ArrayList<String>();out.add(mode(viewLifetime)+" Statistics");
  for(int i=0;i<all.length;i++)if(stat(STAT_KEYS[i],STAT_DEFAULT[i]))out.add(all[i]);
  return out.toArray(String[]::new);
 }
 private String[] rankings(){
  Properties selected=boardLifetime()?life:session;
  var out=new ArrayList<String>();out.add(mode(boardLifetime())+" Leaderboard");
  for(String side:List.of("W:","L:")){
   out.add("Top "+top+(side.equals("W:")?" Jackpots":" Deletes"));
   var keys=selected.stringPropertyNames().stream().filter(k->k.startsWith(side)&&boardCount(selected,k)>0&&Double.isFinite(price(k.substring(2)))).sorted(Comparator.<String>comparingDouble(k->price(k.substring(2))*boardCount(selected,k)).reversed().thenComparing(k->k)).toList();
   int i=0;for(String k:keys){long n=boardCount(selected,k);if(n<=0)continue;out.add((++i)+". "+k.substring(2)+(n>1?" ("+n+")":"")+" "+coins(price(k.substring(2))*n));if(i>=top)break;}
   if(i==0)out.add("No priced rolls");
  }return out.toArray(String[]::new);
 }
 private void rebuild(){if(!dirty&&lastMarket==market.snapshot())return;lastMarket=market.snapshot();mainLines=hudLines();boardLines=rankings();dirty=false;}
 private boolean header(String line){return line.startsWith("Top ");}
 private boolean panelTitle(String line){return line.equals("Session Statistics")||line.equals("Lifetime Statistics")||line.equals("Session Leaderboard")||line.equals("Lifetime Leaderboard");}
 private static final int TITLE_HEIGHT=16, REPEAT_COLOR=0xFFAAAAAA;
 private static final java.util.regex.Pattern REPEAT_SUFFIX=java.util.regex.Pattern.compile(" \\(\\d+\\)$");
 private String repeatSuffix(String label){var m=REPEAT_SUFFIX.matcher(label);return m.find()?m.group():"";}
 private String formatted(String line){return line.startsWith("Net:")||header(line)||panelTitle(line)?"§l"+line:line;}
 private int panelWidth(String[] a){int w=0;for(String line:a)w=Math.max(w,Minecraft.getInstance().font.width(formatted(line)));return w+16;}
 private int panelHeight(String[] a){int h=8;for(int i=0;i<a.length;i++)h+=panelTitle(a[i])?TITLE_HEIGHT:header(a[i])?(i<=1?16:20):11;return h;}
 private int mainLineColor(String line){
  if(line.startsWith("Jackpots:")||line.startsWith("Gain:"))return 0xFF55FF55;
  if(line.startsWith("Deleted:")||line.startsWith("Loss:"))return 0xFFFF5555;
  if(line.startsWith("Net:"))return line.contains("-")?0xFFFF5555:line.contains("+")?0xFF55FF55:0xFFFFFFFF;
  if(line.startsWith("Profit/hr:")||line.startsWith("Session profit/hr:")||line.startsWith("Profit/roll:"))return line.contains("-")?0xFFFF7777:line.contains("+")?0xFF55FFFF:0xFFCCCCCC;
  if(line.startsWith("Streak:"))return 0xFFFFAA00;
  return 0xFFFFFFFF;
 }
 private void draw(GuiGraphicsExtractor g,boolean leaderboard){
  rebuild();String[] a=leaderboard?boardLines:mainLines;float sc=leaderboard?boardScale:scale;
  int w=panelWidth(a);var f=Minecraft.getInstance().font;
  g.pose().pushMatrix();g.pose().translate(leaderboard?bx:x,leaderboard?by:y);g.pose().scale(sc,sc);
  g.fill(-5,-5,w-5,panelHeight(a)-5,(leaderboard?boardOpacity:opacity)<<24);
  int color=0xFFFFFFFF,yy=0;
  for(int i=0;i<a.length;i++){
   String line=a[i];
   if(i==0&&panelTitle(line)){
    int accent=line.startsWith("Lifetime")?0xFFFFD166:0xFF55FFFF;
    String title=formatted(line);
    g.text(f,title,(w-10-f.width(title))/2,yy,accent,true);
    g.fill(0,yy+11,w-10,yy+12,accent);
    yy+=TITLE_HEIGHT;continue;
   }
   if(leaderboard&&header(line)){
    color=line.endsWith("Jackpots")?0xFF55FF55:0xFFFF5555;
    if(i>1){g.fill(0,yy,w-10,yy+1,0xFF777777);yy+=4;}
    g.text(f,formatted(line),0,yy,color,true);g.fill(0,yy+10,w-10,yy+11,color);yy+=16;continue;
   }
   if(leaderboard&&line.matches("[0-9]+\\. .*")){
    int split=line.lastIndexOf(' ');String amount=line.substring(split+1);
    String label=line.substring(0,split);int dot=label.indexOf(". ");
    String index=label.substring(0,dot+2),name=label.substring(dot+2);
    String repeat=repeatSuffix(name);
    String item=name.substring(0,name.length()-repeat.length());
    int nameX=f.width(index);
    g.text(f,index,0,yy,color,true);
    g.text(f,item,nameX,yy,showRarity?market.itemColor(item):color,true);
    if(!repeat.isEmpty())g.text(f,repeat,nameX+f.width(item),yy,REPEAT_COLOR,true);
    g.text(f,amount,w-10-f.width(amount),yy,color,true);
   }else g.text(f,formatted(line),0,yy,leaderboard?color:mainLineColor(line),true);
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
 @Override public void onInitializeClient(){
  instance=this;
  load(life,"lifetime.properties");load(prices,"prices.properties");
  for(String k:new ArrayList<>(prices.stringPropertyNames()))prices.putIfAbsent(Market.normalize(k),prices.getProperty(k));
  loadSettings();loadSession();market.start();
  try{history.backup(false);}catch(IOException e){System.err.println("Archfiend backup failed: "+e);}
  ClientLifecycleEvents.CLIENT_STOPPING.register(mc->{if(lifeDirty)save(life,"lifetime.properties");saveSession();market.stop();});
  ClientTickEvents.END_CLIENT_TICK.register(mc->{history.tick();ticks++;
   if(ticks%1200==0)try{history.backup(false);}catch(IOException e){System.err.println("Archfiend backup failed: "+e);}
   if(ticks%20==0){dirty=true;if(lifeDirty||history.activeSeconds()!=lastSavedActiveSeconds)saveSession();if(lifeDirty){save(life,"lifetime.properties");lifeDirty=false;}}
   if(openDelay>=0&&openDelay--==0)mc.gui.setScreen(new Config(null));
  });
  ClientReceiveMessageEvents.GAME.register((message,overlay)->{if(!overlay)receive(message.getString());});
  HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,Identifier.fromNamespaceAndPath("archfiend_tracker","hud"),(g,t)->{
   var mc=Minecraft.getInstance();if(mc.player==null||mc.gui.screen() instanceof Config||mc.gui.screen() instanceof Editor)return;
   if(visible&&(!hideIdle||history.recentlyActive()))draw(g,false);
   if(board&&(!hideIdle||history.recentlyActive()))draw(g,true);
  });
  // Short alias for the settings screen; leave the full command tree unchanged.
  ClientCommandRegistrationCallback.EVENT.register((d,access)->d.register(literal("aft").executes(c->{openDelay=2;return 1;})
   .then(literal("config").executes(c->{openDelay=2;return 1;}))));
  ClientCommandRegistrationCallback.EVENT.register((d,access)->d.register(literal("archfiend").executes(c->{openDelay=2;return 1;})
   .then(literal("config").executes(c->{openDelay=2;return 1;}))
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
   .then(literal("reset").executes(c->{resetSession();c.getSource().sendFeedback(Component.literal("Session reset; lifetime and history preserved"));return 1;}))
   .then(literal("toggle").executes(c->{visible=!visible;saveSettings();return 1;}))
   .then(literal("items").executes(c->{for(String k:new TreeSet<>(session.stringPropertyNames()))c.getSource().sendFeedback(Component.literal(k+": "+count(session,k)));return 1;}))
   .then(literal("position").then(argument("x",IntegerArgumentType.integer(3)).then(argument("y",IntegerArgumentType.integer(3)).executes(c->{x=IntegerArgumentType.getInteger(c,"x");y=IntegerArgumentType.getInteger(c,"y");saveSettings();return 1;}))))
   .then(literal("price").then(argument("item",StringArgumentType.string()).then(argument("coins",DoubleArgumentType.doubleArg(0)).executes(c->{prices.setProperty(Market.normalize(StringArgumentType.getString(c,"item")),Double.toString(DoubleArgumentType.getDouble(c,"coins")));save(prices,"prices.properties");dirty=true;c.getSource().sendFeedback(Component.literal("Manual price saved"));return 1;}))))));
 }

 private final class Config extends Screen {
  int tab=0,offset=0; boolean sliding=false,confirmBoardReset=false; final Screen parent;
  Config(Screen parent){super(Component.literal("Archfiend settings"));this.parent=parent;}
  @Override public boolean isPauseScreen(){return false;}
  @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float t){}
  int left(){int panel=Math.min(width-16,Math.max(320,Math.min(560,(int)(width*0.65))));return (width-panel)/2;}
  int right(){return width-left();}int topY(){return Math.max(8,height/12);}int bottom(){return height-topY();}
  int side(){return left()+Math.min(112,(right()-left())/4);}int start(){return topY()+62;}
  int modeButtonWidth(){return Math.min(78,(right()-left()-24)/2);}
  int modeButtonX(boolean lifetime){return (left()+right())/2+(lifetime?2:-modeButtonWidth()-2);}
  int modeButtonY(){return topY()+31;}
  boolean modeHit(MouseButtonEvent e,boolean lifetime){int x=modeButtonX(lifetime),y=modeButtonY();return e.x()>=x&&e.x()<x+modeButtonWidth()&&e.y()>=y&&e.y()<y+20;}
  void drawModeButton(GuiGraphicsExtractor g,boolean lifetime){var f=Minecraft.getInstance().font;int x=modeButtonX(lifetime),y=modeButtonY(),w=modeButtonWidth();boolean selected=viewLifetime==lifetime;g.fill(x,y,x+w,y+20,selected?0xFF285C38:0xFF454550);String label=mode(lifetime);g.text(f,label,x+(w-f.width(label))/2,y+6,selected?0xFF77FF99:0xFFFFFFFF,true);}
  int rh(){return 44;}int capacity(){return Math.max(1,(bottom()-start()-20)/rh());}
  String on(boolean value){return value?"ON":"OFF";}
  String[][] rows(){return switch(tab){
   case 0 -> new String[][]{
    {"Enable HUD",on(visible),"Show the tracker overlay."},
    {"HUD position","Edit","Drag or resize the overlay."},
    {"Compact prices",on(compact),"Use K, M and B for values."},
    {"Background opacity",Math.round(opacity*100f/255)+"%","Drag to adjust darkness."},
    {"Reset HUD position","Reset","Restore original layout."},
    {"HUD period",mode(viewLifetime),"Switch session / lifetime totals."},
    {"Hide when idle",on(hideIdle),"Hide after 2 minutes without a roll."}
   };
   case 1 -> new String[][]{
    {"Bazaar pricing",order?"Sell order":"Instant sell","Choose price valuation method."},
    {"Market prices","Refresh","Request updated market prices."},
    {"Market status","View",market.status()}
   };
   case 2 -> new String[][]{
    {"Enable leaderboard",on(board),"Show jackpots and deletes."},
    {"Top entries",Integer.toString(top),"Cycle from 1 to 10."},
    {"Leaderboard position","Edit","Drag or resize leaderboard."},
    {"Reset position","Reset","Restore leaderboard layout."},
    {"Item rarity colours",on(showRarity),"Colours from Hypixel's item catalogue."},
    {"Leaderboard period",boardMode(),"Follow HUD or choose a separate period."},
    {"Reset lifetime leaderboard",confirmBoardReset?"Confirm":"Reset","Start fresh rankings; keep lifetime totals and history."}
   };
   case 3 -> {
    String[][] a=new String[STAT_NAMES.length][3];
    for(int i=0;i<a.length;i++){a[i][0]=STAT_NAMES[i];a[i][1]=on(stat(STAT_KEYS[i],STAT_DEFAULT[i]));a[i][2]=i>=13?"Largest single tracked roll at current estimated price.":"Show this statistic in the HUD.";}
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
   default -> new String[][]{
    {"Profit milestones",on(milestones),"Notify when net passes a threshold."},
    {"Milestone amount",milestoneMillions+"M","Cycle 1, 5, 10, 25, 50, 100M."},
    {"Create backup","Backup","Save a copy of statistics and settings."},
    {"Lifetime streak record",Integer.toString(RollHistory.lifetimeBest(life,true)),"Longest jackpot streak since v0.7.0."},
    {"Lifetime delete streak",Integer.toString(RollHistory.lifetimeBest(life,false)),"Longest delete streak since v0.7.0."}
   };
  };}
  @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float t){
   var f=Minecraft.getInstance().font;int l=left(),r=right(),y=topY(),b=bottom(),side=side();
   g.fill(l-2,y-2,r+2,b+2,0xFF555560);g.fill(l,y,r,b,0xFF17171D);
   g.fill(l+4,y+4,r-4,y+26,0xFF25252E);
   String title="Archfiend Tracker | Settings";g.text(f,title,(l+r-f.width(title))/2,y+11,0xFF77FF99,true);
   drawModeButton(g,false);drawModeButton(g,true);
   g.fill(l+5,start()-6,side,b-5,0xFF202028);
   String[] tabs={"Display","Pricing","Leaderboard","Statistics","History","Advanced"};
   for(int i=0;i<tabs.length;i++){
    int yy=start()+i*24;g.fill(l+9,yy,side-4,yy+21,i==tab?0xFF41414F:0xFF282830);
    g.text(f,tabs[i],l+13,yy+6,i==tab?0xFF77FF99:0xFFFFFFFF,true);
   }
   String[][] rows=rows();int x=side+6;
   for(int i=offset;i<Math.min(rows.length,offset+capacity());i++){
    int yy=start()+(i-offset)*rh();g.fill(x,yy,r-6,yy+rh()-4,0xFF282830);
    String titleRow=rows[i][0];int limit=Math.max(45,(r-6-x)/2-14);
    while(f.width(titleRow)>limit&&titleRow.length()>3)titleRow=titleRow.substring(0,titleRow.length()-2)+"…";
    g.text(f,titleRow,x+6,yy+5,0xFFFFFFFF,true);
    String v=rows[i][1];int split=x+(r-6-x)/2;int end=r-12;int control=Math.min(split-5,x+100);
    if(tab==0&&i==3){g.fill(x+6,yy+23,control,yy+29,0xFF101014);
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
   g.text(f,"Esc: save & close | Scroll: more",side+8,b-13,0xFFAAAAAA,true);
  }
  void slider(double mx){int x=side()+6,control=Math.min(x+(right()-6-x)/2-5,x+100);
   opacity=Math.clamp((int)Math.round(255*(mx-x-6)/Math.max(1,control-x-6)),0,255);dirty=true;}
  @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){
   if(e.button()!=0)return false;
   if(modeHit(e,false)){setHudPeriod(false);return true;}
   if(modeHit(e,true)){setHudPeriod(true);return true;}
   if(e.y()<start()||e.y()>=bottom()-20||e.x()<left()||e.x()>right())return false;
   if(e.x()<side()){
    int i=(int)(e.y()-start())/24;if(i<6){tab=i;offset=0;confirmBoardReset=false;}return true;
   }
   int i=offset+(int)(e.y()-start())/rh();if(i>=rows().length||i>=offset+capacity())return false;
   if(tab!=2||i!=6)confirmBoardReset=false;
   switch(tab){
    case 0 -> {switch(i){
     case 0 -> visible=!visible;
     case 1 -> {Minecraft.getInstance().gui.setScreen(new Editor(false,parent));return true;}
     case 2 -> compact=!compact;
     case 3 -> {sliding=true;slider(e.x());}
     case 4 -> {x=y=8;scale=1;}
     case 5 -> {setHudPeriod(!viewLifetime);return true;}
     case 6 -> hideIdle=!hideIdle;
    }}
    case 1 -> {if(i==0)order=!order;else if(i==1)market.request();else if(i==2)notifyPlayer(market.status());}
    case 2 -> {switch(i){
     case 0 -> board=!board;
     case 1 -> top=top%10+1;
     case 2 -> {Minecraft.getInstance().gui.setScreen(new Editor(true,parent));return true;}
     case 3 -> {bx=180;by=8;boardScale=1;}
     case 4 -> showRarity=!showRarity;
     case 5 -> boardPeriod=(boardPeriod+1)%3;
     case 6 -> {if(!confirmBoardReset){confirmBoardReset=true;return true;}
      confirmBoardReset=false;try{resetLifetimeBoard();notifyPlayer("Lifetime leaderboard reset; statistics preserved.");}catch(IOException ex){notifyPlayer("Leaderboard reset failed: "+ex.getMessage());}return true;}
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
    }}
   }
   saveSettings();return true;
  }
  @Override public boolean mouseDragged(MouseButtonEvent e,double a,double b){if(!sliding)return false;slider(e.x());return true;}
  @Override public boolean mouseReleased(MouseButtonEvent e){if(!sliding)return false;sliding=false;saveSettings();return true;}
  @Override public boolean mouseScrolled(double mx,double my,double a,double b){offset=Math.clamp(offset+(b<0?1:-1),0,Math.max(0,rows().length-capacity()));return true;}
  @Override public void onClose(){saveSettings();Minecraft.getInstance().gui.setScreen(parent);}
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
