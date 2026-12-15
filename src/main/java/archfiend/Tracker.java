package archfiend;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
public class Tracker implements ClientModInitializer {
 private final Properties life=new Properties(), prices=new Properties();
 private final Properties session=new Properties();
 private final Path dir=FabricLoader.getInstance().getConfigDir().resolve("archfiend-tracker");
 private boolean visible=true; private int x=8,y=8;
 private void load(Properties p,String name){try(var in=Files.newInputStream(dir.resolve(name))){p.load(in);}catch(IOException ignored){}}
 private void save(Properties p,String name){try{Files.createDirectories(dir);Path tmp=dir.resolve(name+".tmp");try(var out=Files.newOutputStream(tmp)){p.store(out,"Archfiend Tracker");}Files.move(tmp,dir.resolve(name),StandardCopyOption.REPLACE_EXISTING);}catch(IOException e){System.err.println("Archfiend Tracker save failed: "+e);}}
 private long count(Properties p,String key){try{return Long.parseLong(p.getProperty(key,"0"));}catch(NumberFormatException e){return 0;}}
 private void add(Properties p,String key){p.setProperty(key,Long.toString(count(p,key)+1));}
 private double price(String item){try{return Double.parseDouble(prices.getProperty(item,"NaN"));}catch(NumberFormatException e){return Double.NaN;}}
 private void receive(String msg){var r=Parser.parse(msg);if(r==null)return;String key=(r.win()?"W:":"L:")+r.item();add(session,key);add(life,key);save(life,"lifetime.properties");}
 private String[] lines(Properties p){long w=0,l=0,unknown=0;double gain=0,loss=0;for(String k:p.stringPropertyNames()){long n=count(p,k);boolean win=k.startsWith("W:");if(!win&&!k.startsWith("L:"))continue;if(win)w+=n;else l+=n;double v=price(k.substring(2));if(!Double.isFinite(v)){unknown+=n;continue;}if(win)gain+=v*n;else loss+=v*n;}return new String[]{"Archfiend Tracker","Rolls: "+(w+l),"Jackpots: "+w,"Deleted: "+l,String.format(Locale.ROOT,"Win rate: %.2f%%",w+l==0?0:100.0*w/(w+l)),String.format(Locale.ROOT,"Gain: +%,.0f",gain),String.format(Locale.ROOT,"Loss: -%,.0f",loss),String.format(Locale.ROOT,"Net: %,+.0f",gain-loss),"Unpriced rolls: "+unknown};}
 private int show(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s,Properties p){for(String line:lines(p))s.sendFeedback(Component.literal(line));return 1;}
 @Override public void onInitializeClient(){load(life,"lifetime.properties");load(prices,"prices.properties");
 ClientReceiveMessageEvents.GAME.register((message,overlay)->{if(!overlay)receive(message.getString());});
 HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,Identifier.fromNamespaceAndPath("archfiend_tracker","hud"),(g,t)->{var mc=Minecraft.getInstance();if(!visible||mc.player==null)return;String[] a=lines(session);int width=0;for(String line:a)width=Math.max(width,mc.font.width(line));g.fill(x-3,y-3,x+width+3,y+a.length*11+2,0x99000000);for(int i=0;i<a.length;i++)g.text(mc.font,a[i],x,y+i*11,i==0?0xFFFF77FF:i==2||i==5?0xFF55FF55:i==3||i==6?0xFFFF5555:0xFFFFFFFF,true);});
 ClientCommandRegistrationCallback.EVENT.register((d,access)->d.register(literal("archfiend").executes(c->show(c.getSource(),session))
 .then(literal("lifetime").executes(c->show(c.getSource(),life)))
 .then(literal("reset").executes(c->{session.clear();c.getSource().sendFeedback(Component.literal("Session reset"));return 1;}))
 .then(literal("toggle").executes(c->{visible=!visible;return 1;}))
 .then(literal("items").executes(c->{for(String k:new TreeSet<>(session.stringPropertyNames()))c.getSource().sendFeedback(Component.literal(k+": "+count(session,k)));return 1;}))
 .then(literal("position").then(argument("x",IntegerArgumentType.integer(3)).then(argument("y",IntegerArgumentType.integer(3)).executes(c->{x=IntegerArgumentType.getInteger(c,"x");y=IntegerArgumentType.getInteger(c,"y");return 1;}))))
 .then(literal("price").then(argument("item",StringArgumentType.string()).then(argument("coins",DoubleArgumentType.doubleArg(0)).executes(c->{prices.setProperty(StringArgumentType.getString(c,"item"),Double.toString(DoubleArgumentType.getDouble(c,"coins")));save(prices,"prices.properties");return 1;}))))));
 }
}
