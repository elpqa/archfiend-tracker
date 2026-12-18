package archfiend;
import java.nio.file.*;
import java.util.*;
public final class TestAnalytics {
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void eq(double a,double b,String m){ok(Math.abs(a-b)<1e-8,m+": "+a+" vs "+b);}
 public static void main(String[] args)throws Exception{
  Properties p=new Properties();p.setProperty("W:Umber Key x2","3");p.setProperty("L:Potato","2");
  var entries=List.of(new RollHistory.Entry(1,true,"Umber Key",2,100),new RollHistory.Entry(2,true,"Umber Key",2,Double.NaN),new RollHistory.Entry(3,false,"Potato",1,10));
  Analytics.migrate(p,entries);Analytics.migrate(p,entries);var v=Analytics.value(p,"W:Umber Key x2",true,k->999);
  ok(v.rolls()==3&&v.priced()==1,"legacy counts preserved, migration idempotent");eq(v.sum(),100,"recorded price not revalued");
  Analytics.initBoard(p);ok(Analytics.recover(p,k->200),"recover pending");ok(Analytics.recover(p,k->200,"hb."),"recover board pending");v=Analytics.value(p,"W:Umber Key x2",true,k->999);ok(v.priced()==2,"old missing roll stays unknown");eq(v.sum(),300,"pending priced once");ok(!Analytics.recover(p,k->500),"no duplicate recovery");eq(Analytics.value(p,"W:Umber Key x2",false,k->400).sum(),1200,"live mode");
  Analytics.resetBoard(p);eq(Analytics.boardValue(p,"W:Umber Key x2",0).sum(),0,"reset board");eq(Analytics.value(p,"W:Umber Key x2",true,k->999).sum(),300,"preserve lifetime after board reset");Analytics.record(p,"W:Umber Key x2",50,"hb.");eq(Analytics.boardValue(p,"W:Umber Key x2",1).sum(),50,"new leaderboard rolls");
  eq(Analytics.roi(300,100),50,"ROI");eq(Analytics.breakEven(300,100,3,2),100d/3,"break even");
  Properties path=new Properties();Analytics.updatePath(path,200);Analytics.updatePath(path,-300);Analytics.updatePath(path,50);eq(Analytics.d(path,"path.peak"),200,"peak");eq(Analytics.d(path,"path.drawdown"),300,"drawdown");
  Path dir=Files.createTempDirectory("aft-analytics-");Path backup=dir.resolve("backups/test");Properties a=new Properties();a.setProperty("W:Potato","1");DataFiles.write(backup.resolve("lifetime.properties"),a);a.setProperty("W:Potato","99");DataFiles.write(dir.resolve("lifetime.properties"),a);Path safety=DataFiles.restore(dir,"test");ok(DataFiles.read(dir.resolve("lifetime.properties")).getProperty("W:Potato").equals("1"),"restore");ok(DataFiles.read(safety.resolve("lifetime.properties")).getProperty("W:Potato").equals("99"),"restore safety");ok(!DataFiles.safeName("../outside"),"path traversal blocked");
  ok(Market.newer("v1.0.2")&&Market.newer("v1.1.0")&&!Market.newer("v1.0.1")&&!Market.newer("v1.0.0")&&!Market.newer("v0.9.9"),"release comparison");
  Properties book=new Properties();String bookKey="L:First Strike V";book.setProperty(bookKey,"1");Analytics.record(book,bookKey,Double.NaN);
  var pending=Analytics.value(book,bookKey,true,k->Double.NaN);ok(pending.rolls()==1&&pending.priced()==0,"unpriced book deletion still counts");
  Map<String,Double> bazaar=Map.of("enchantment first strike 5",50_000_000d);
  ok(Analytics.recover(book,k->bazaar.getOrDefault(Parser.priceKey(Market.normalize(Parser.stack(k).name()),bazaar.keySet()),Double.NaN)),"recover book price");
  var priced=Analytics.value(book,bookKey,true,k->Double.NaN);ok(priced.rolls()==1&&priced.priced()==1,"recovery does not double-count");eq(priced.sum(),50_000_000d,"correct book tier price");
  System.out.println("Analytics, historical pricing, leaderboard reset, backup restore and version checks passed");
 }
}
