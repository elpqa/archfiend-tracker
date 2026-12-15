package archfiend;
import java.util.*;
import java.util.function.ToDoubleFunction;
/** Persisted historical estimates alongside existing W:/L: roll counts. */
final class Analytics {
 record Value(long rolls,long priced,double sum,double max) {}
 static long n(Properties p,String k){try{return Math.max(0,Long.parseLong(p.getProperty(k,"0")));}catch(Exception e){return 0;}}
 static double d(Properties p,String k){try{double x=Double.parseDouble(p.getProperty(k,"0"));return Double.isFinite(x)?x:0;}catch(Exception e){return 0;}}
 static boolean rollKey(String k){return k.startsWith("W:")||k.startsWith("L:");}
 static void put(Properties p,String k,long x){p.setProperty(k,Long.toString(x));}
 static void put(Properties p,String k,double x){p.setProperty(k,Double.toString(x));}
 static void record(Properties p,String k,double v){record(p,k,v,"h.");}
 static void record(Properties p,String k,double v,String prefix){
  if(Double.isFinite(v)&&v>=0){put(p,prefix+"n:"+k,n(p,prefix+"n:"+k)+1);put(p,prefix+"sum:"+k,d(p,prefix+"sum:"+k)+v);put(p,prefix+"max:"+k,Math.max(v,d(p,prefix+"max:"+k)));}
  else put(p,prefix+"pending:"+k,n(p,prefix+"pending:"+k)+1);
 }
 static void migrate(Properties p,List<RollHistory.Entry> entries){
  if(p.containsKey("h.version"))return;
  for(var e:entries){String base=(e.jackpot()?"W:":"L:");String name=Market.normalize(e.item());
   String key=p.stringPropertyNames().stream().filter(k->k.startsWith(base)).filter(k->{var st=Parser.stack(k.substring(2));return st.quantity()==e.quantity()&&Market.normalize(st.name()).equals(name)&&n(p,"h.n:"+k)+n(p,"h.pending:"+k)<n(p,k);}).sorted().findFirst().orElse(null);
   if(key!=null)record(p,key,e.coins());
  }
  p.setProperty("h.version","1");
 }
 static boolean recover(Properties p,ToDoubleFunction<String> price){return recover(p,price,"h.");}
 static boolean recover(Properties p,ToDoubleFunction<String> price,String prefix){boolean changed=false;
  for(String k:new ArrayList<>(p.stringPropertyNames()))if(k.startsWith(prefix+"pending:")){String key=k.substring(prefix.length()+8);long count=n(p,k);double v=price.applyAsDouble(key.substring(2));if(count>0&&Double.isFinite(v)&&v>=0){put(p,prefix+"n:"+key,n(p,prefix+"n:"+key)+count);put(p,prefix+"sum:"+key,d(p,prefix+"sum:"+key)+v*count);put(p,prefix+"max:"+key,Math.max(d(p,prefix+"max:"+key),v));p.remove(k);changed=true;}}
  return changed;
 }
 static Value value(Properties p,String k,boolean historical,ToDoubleFunction<String> price){long count=n(p,k);if(historical)return new Value(count,Math.min(count,n(p,"h.n:"+k)),d(p,"h.sum:"+k),d(p,"h.max:"+k));double v=price.applyAsDouble(k.substring(2));return Double.isFinite(v)?new Value(count,count,v*count,v):new Value(count,0,0,0);}
 static void initBoard(Properties life){if(life.containsKey("hb.version"))return;for(String k:life.stringPropertyNames())if(rollKey(k)&&n(life,"v7.boardBaseline:"+k)==0){for(String metric:List.of("n:","sum:","max:","pending:")){String v=life.getProperty("h."+metric+k);if(v!=null)life.setProperty("hb."+metric+k,v);}}life.setProperty("hb.version","1");}
 static Value boardValue(Properties life,String k,long count){return new Value(count,Math.min(count,n(life,"hb.n:"+k)),d(life,"hb.sum:"+k),d(life,"hb.max:"+k));}
 static void resetBoard(Properties life){for(String k:new ArrayList<>(life.stringPropertyNames()))if(k.startsWith("hb."))life.remove(k);life.setProperty("hb.version","1");}
 static void updatePath(Properties p,double delta){if(!Double.isFinite(delta)){put(p,"path.unknown",n(p,"path.unknown")+1);return;}double net=d(p,"path.net")+delta,peak=Math.max(d(p,"path.peak"),net);put(p,"path.net",net);put(p,"path.peak",peak);put(p,"path.drawdown",Math.max(d(p,"path.drawdown"),peak-net));}
 static double roi(double gain,double loss){return gain+loss>0?100*(gain-loss)/(gain+loss):Double.NaN;}
 static double breakEven(double gain,double loss,long w,long l){if(w==0||l==0)return Double.NaN;double a=gain/w,b=loss/l;return a+b>0?100*b/(a+b):Double.NaN;}
}
