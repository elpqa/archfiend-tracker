package archfiend;
import java.nio.file.*;
import java.util.*;
import java.io.*;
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
 private Market.Snapshot lastMarket; private String[] mainLines={}, boardLines={}; private int netColor=0xFFFFFFFF;
 private int integer(String k,int d,int min,int max){try{return Math.clamp(Integer.parseInt(settings.getProperty(k)),min,max);}catch(Exception e){return d;}}
 private boolean bool(String k,boolean d){return Boolean.parseBoolean(settings.getProperty(k,Boolean.toString(d)));}
 private void loadSettings(){load(settings,"hud-v6.properties");x=integer("x",8,3,10000);y=integer("y",8,3,10000);bx=integer("bx",180,3,10000);by=integer("by",8,3,10000);scale=integer("scale",10,5,20)/10f;boardScale=integer("boardScale",10,5,20)/10f;opacity=integer("opacity",153,0,255);boardOpacity=integer("boardOpacity",153,0,255);top=integer("top",5,1,10);visible=bool("visible",true);compact=bool("compact",false);order=bool("order",false);board=bool("board",false);}
 private void saveSettings(){Object[] vals={"x",x,"y",y,"bx",bx,"by",by,"scale",Math.round(scale*10),"boardScale",Math.round(boardScale*10),"opacity",opacity,"boardOpacity",boardOpacity,"top",top,"visible",visible,"compact",compact,"order",order,"board",board};for(int i=0;i<vals.length;i+=2)settings.setProperty(vals[i].toString(),vals[i+1].toString());save(settings,"hud-v6.properties");dirty=true;}
 private boolean lifeDirty=false;
 private String coins(double v){if(!compact||Math.abs(v)<1000)return String.format(Locale.ROOT,"%,.0f",v);String[] u={"K","M","B","T"};int i=0;v/=1000;while(Math.abs(v)>=999.995&&i<3){v/=1000;i++;}return String.format(Locale.ROOT,"%.2f",v).replaceAll("0+$", "").replaceAll("\\.$", "")+u[i];}
 private String signed(double v){return (v>=0?"+":"-")+coins(Math.abs(v));}
 private void load(Properties p,String name){try(var in=Files.newInputStream(dir.resolve(name))){p.load(in);}catch(IOException ignored){}}
 private void save(Properties p,String name){try{Files.createDirectories(dir);Path tmp=dir.resolve(name+".tmp");try(var out=Files.newOutputStream(tmp)){p.store(out,"Archfiend Tracker");}Files.move(tmp,dir.resolve(name),StandardCopyOption.REPLACE_EXISTING);}catch(IOException e){System.err.println("Archfiend Tracker save failed: "+e);}}
 private long count(Properties p,String key){try{return Long.parseLong(p.getProperty(key,"0"));}catch(NumberFormatException e){return 0;}}
 private void add(Properties p,String key){p.setProperty(key,Long.toString(count(p,key)+1));}
 private double price(String item){String n=Market.normalize(item);try{String v=prices.getProperty(n);if(v!=null)return Double.parseDouble(v);}catch(NumberFormatException ignored){}var snap=market.snapshot();if(System.currentTimeMillis()-snap.time()>86400000)return Double.NaN;return (order?snap.order():snap.instant()).getOrDefault(n,Double.NaN);}
 private void receive(String msg){var r=Parser.parse(msg);if(r==null)return;String key=(r.win()?"W:":"L:")+r.item();add(session,key);add(life,key);dirty=true;lifeDirty=true;}
 private String[] lines(Properties p){long w=0,l=0,unknown=0;double gain=0,loss=0;for(String k:p.stringPropertyNames()){long n=count(p,k);boolean win=k.startsWith("W:");if(!win&&!k.startsWith("L:"))continue;if(win)w+=n;else l+=n;double v=price(k.substring(2));if(!Double.isFinite(v)){unknown+=n;continue;}if(win)gain+=v*n;else loss+=v*n;}if(p==session)netColor=gain>loss?0xFF55FF55:gain<loss?0xFFFF5555:0xFFFFFFFF;return new String[]{"Rolls: "+(w+l),"Jackpots: "+w,"Deleted: "+l,String.format(Locale.ROOT,"Win rate: %.2f%%",w+l==0?0:100.0*w/(w+l)),"Gain: +"+coins(gain),"Loss: -"+coins(loss),"Net: "+(unknown>0?"~":"")+signed(gain-loss),"Unpriced rolls: "+unknown};}
 private String[] rankings(){var out=new ArrayList<String>();for(String side:List.of("W:","L:")){out.add("Top "+top+(side.equals("W:")?" Jackpots":" Deletes"));var keys=session.stringPropertyNames().stream().filter(k->k.startsWith(side)&&Double.isFinite(price(k.substring(2)))).sorted(Comparator.<String>comparingDouble(k->price(k.substring(2))).reversed().thenComparing(k->k)).toList();int i=0;for(String k:keys){for(long n=0;n<count(session,k)&&i<top;n++)out.add((++i)+". "+k.substring(2)+" "+coins(price(k.substring(2))));if(i>=top)break;}if(i==0)out.add("No priced rolls");}return out.toArray(String[]::new);}
 private void rebuild(){if(!dirty&&lastMarket==market.snapshot())return;lastMarket=market.snapshot();mainLines=Arrays.copyOf(lines(session),7);boardLines=rankings();dirty=false;}
 private int panelWidth(String[] a){int w=0;for(String line:a)w=Math.max(w,Minecraft.getInstance().font.width(line.startsWith("Net:")?"§l"+line:line));return w+6;}
 private void draw(GuiGraphicsExtractor g,boolean leaderboard){rebuild();String[] a=leaderboard?boardLines:mainLines;float sc=leaderboard?boardScale:scale;g.pose().pushMatrix();g.pose().translate(leaderboard?bx:x,leaderboard?by:y);g.pose().scale(sc,sc);g.fill(-3,-3,panelWidth(a)-3,a.length*11+2,(leaderboard?boardOpacity:opacity)<<24);int color=0xFFFFFFFF;for(int i=0;i<a.length;i++){String line=a[i];if(leaderboard){if(line.startsWith("Top "))color=line.endsWith("Jackpots")?0xFF55FF55:0xFFFF5555;}else color=i==1||i==4?0xFF55FF55:i==2||i==5?0xFFFF5555:i==6?netColor:0xFFFFFFFF;g.text(Minecraft.getInstance().font,line.startsWith("Net:")?"§l"+line:line,0,i*11,color,true);}g.pose().popMatrix();}
 private int show(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s,Properties p){for(String line:lines(p))s.sendFeedback(Component.literal(line));return 1;}
 @Override public void onInitializeClient(){load(life,"lifetime.properties");load(prices,"prices.properties");for(String k:new ArrayList<>(prices.stringPropertyNames()))prices.putIfAbsent(Market.normalize(k),prices.getProperty(k));loadSettings();market.start();
 ClientLifecycleEvents.CLIENT_STOPPING.register(mc->{if(lifeDirty)save(life,"lifetime.properties");market.stop();});
 ClientTickEvents.END_CLIENT_TICK.register(mc->{if(++ticks%20==0&&lifeDirty){save(life,"lifetime.properties");lifeDirty=false;}if(openDelay>=0&&openDelay--==0)mc.gui.setScreen(new Config());});
 ClientReceiveMessageEvents.GAME.register((message,overlay)->{if(!overlay)receive(message.getString());});
 HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,Identifier.fromNamespaceAndPath("archfiend_tracker","hud"),(g,t)->{var mc=Minecraft.getInstance();if(mc.player==null||mc.gui.screen() instanceof Config||mc.gui.screen() instanceof Editor)return;if(visible)draw(g,false);if(board)draw(g,true);});
 ClientCommandRegistrationCallback.EVENT.register((d,access)->d.register(literal("archfiend").executes(c->{openDelay=2;return 1;})
 .then(literal("config").executes(c->{openDelay=2;return 1;}))
 .then(literal("session").executes(c->show(c.getSource(),session)))
 .then(literal("status").executes(c->{c.getSource().sendFeedback(Component.literal(market.status()));return 1;}))
 .then(literal("refresh").executes(c->{market.request();c.getSource().sendFeedback(Component.literal("Price refresh queued"));return 1;}))
 .then(literal("leaderboard").executes(c->{board=!board;saveSettings();return 1;}))
 .then(literal("lifetime").executes(c->show(c.getSource(),life)))
 .then(literal("reset").executes(c->{session.clear();dirty=true;c.getSource().sendFeedback(Component.literal("Session reset"));return 1;}))
 .then(literal("toggle").executes(c->{visible=!visible;saveSettings();return 1;}))
 .then(literal("items").executes(c->{for(String k:new TreeSet<>(session.stringPropertyNames()))c.getSource().sendFeedback(Component.literal(k+": "+count(session,k)));return 1;}))
 .then(literal("position").then(argument("x",IntegerArgumentType.integer(3)).then(argument("y",IntegerArgumentType.integer(3)).executes(c->{x=IntegerArgumentType.getInteger(c,"x");y=IntegerArgumentType.getInteger(c,"y");saveSettings();return 1;}))))
 .then(literal("price").then(argument("item",StringArgumentType.string()).then(argument("coins",DoubleArgumentType.doubleArg(0)).executes(c->{prices.setProperty(Market.normalize(StringArgumentType.getString(c,"item")),Double.toString(DoubleArgumentType.getDouble(c,"coins")));save(prices,"prices.properties");dirty=true;c.getSource().sendFeedback(Component.literal("Manual price saved"));return 1;}))))));
 }

 private final class Config extends Screen {
  int tab=0;
  Config(){super(Component.literal("Archfiend settings"));}
  @Override public boolean isPauseScreen(){return false;}
  @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float t){}
  String[] rows(){return switch(tab){case 0->new String[]{"HUD: "+visible,"Move / resize HUD","Compact prices: "+compact,"Opacity: "+opacity,"Reset HUD position"};case 1->new String[]{"Pricing: "+(order?"Sell order":"Instant sell"),"Refresh market prices",market.status()};default->new String[]{"Leaderboard: "+board,"Top entries: "+top,"Move / resize leaderboard","Reset leaderboard position"};};}
  @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float t){var f=Minecraft.getInstance().font;g.fill(5,5,width-5,height-5,0xFF17171D);g.text(f,"Archfiend Tracker | Settings",15,15,0xFF77FF99,true);String[] tabs={"Display","Pricing","Leaderboard"};for(int i=0;i<3;i++){g.fill(10,35+i*24,100,56+i*24,i==tab?0xFF454550:0xFF282830);g.text(f,tabs[i],15,42+i*24,0xFFFFFFFF,true);}String[] r=rows();for(int i=0;i<r.length;i++){g.fill(106,35+i*24,width-10,56+i*24,0xFF282830);g.text(f,r[i],111,42+i*24,0xFFFFFFFF,true);}g.text(f,"Esc: save and close",15,height-16,0xFFFFFFFF,true);}
  @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){if(e.button()!=0||e.y()<35)return false;int i=(int)(e.y()-35)/24;if(e.x()<100){if(i<3)tab=i;return true;}if(i>=rows().length)return false;switch(tab){case 0->{switch(i){case 0->visible=!visible;case 1->{Minecraft.getInstance().gui.setScreen(new Editor(false));return true;}case 2->compact=!compact;case 3->opacity=(opacity+51)%306;case 4->{x=y=8;scale=1;}}}case 1->{if(i==0)order=!order;else if(i==1)market.request();}case 2->{switch(i){case 0->board=!board;case 1->top=top%10+1;case 2->{Minecraft.getInstance().gui.setScreen(new Editor(true));return true;}case 3->{bx=180;by=8;boardScale=1;}}}}saveSettings();return true;}
  @Override public void onClose(){saveSettings();super.onClose();}
 }
 private final class Editor extends Screen {
  final boolean b;boolean dragging;double dx,dy;
  Editor(boolean b){super(Component.literal("HUD editor"));this.b=b;}
  @Override public boolean isPauseScreen(){return false;}
  @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float t){}
  int px(){return b?bx:x;}int py(){return b?by:y;}float sc(){return b?boardScale:scale;}String[] rows(){rebuild();return b?boardLines:mainLines;}
  void move(int xx,int yy){xx=Math.max(3,Math.min(xx,width-(int)(panelWidth(rows())*sc())-3));yy=Math.max(3,Math.min(yy,height-(int)((rows().length*11+5)*sc())-3));if(b){bx=xx;by=yy;}else{x=xx;y=yy;}}
  boolean hit(double mx,double my){return mx>=px()-3*sc()&&mx<=px()+panelWidth(rows())*sc()&&my>=py()-3*sc()&&my<=py()+(rows().length*11+5)*sc();}
  @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float t){move(px(),py());draw(g,b);g.text(Minecraft.getInstance().font,"Drag | Scroll: resize | Right click: opacity | Esc: save",8,height-12,0xFFFFFFFF,true);}
  @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){if(!hit(e.x(),e.y()))return false;if(e.button()==0){dragging=true;dx=e.x()-px();dy=e.y()-py();return true;}if(e.button()==1){if(b)boardOpacity=(boardOpacity+51)%306;else opacity=(opacity+51)%306;saveSettings();return true;}return false;}
  @Override public boolean mouseDragged(MouseButtonEvent e,double a,double c){if(!dragging)return false;move((int)(e.x()-dx),(int)(e.y()-dy));return true;}
  @Override public boolean mouseReleased(MouseButtonEvent e){if(!dragging)return false;dragging=false;saveSettings();return true;}
  @Override public boolean mouseScrolled(double mx,double my,double a,double c){if(!hit(mx,my)||c==0)return false;float v=Math.clamp(Math.round(sc()*10)+(c>0?1:-1),5,20)/10f;if(b)boardScale=v;else scale=v;move(px(),py());saveSettings();return true;}
  @Override public void onClose(){saveSettings();Minecraft.getInstance().gui.setScreen(new Config());}
 }
}
