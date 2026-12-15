package archfiend;
import java.io.*;
import java.nio.file.*;
import java.util.*;
final class DataFiles {
 static Properties read(Path file)throws IOException{Properties p=new Properties();if(Files.exists(file))try(var in=Files.newInputStream(file)){p.load(in);}return p;}
 static void write(Path file,Properties p)throws IOException{Files.createDirectories(file.getParent());Path tmp=file.resolveSibling(file.getFileName()+".tmp");try(var out=Files.newOutputStream(tmp)){p.store(out,"Archfiend Tracker");}Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
 static List<Path> archives(Path dir){try(var stream=Files.list(dir)){return stream.filter(p->p.getFileName().toString().matches("archive-[0-9]+\\.properties")).sorted(Comparator.reverseOrder()).toList();}catch(IOException e){return List.of();}}
 static boolean safeName(String s){return s.matches("[A-Za-z0-9_-]{1,48}");}
 static List<Path> data(Path dir)throws IOException{if(!Files.isDirectory(dir))return List.of();try(var stream=Files.list(dir)){return stream.filter(Files::isRegularFile).filter(p->allowed(p.getFileName().toString())).toList();}}
 static boolean allowed(String s){return Set.of("lifetime.properties","session-v7.properties","prices.properties","hud-v6.properties","history-v7.jsonl").contains(s)||s.matches("archive-[0-9]+\\.properties");}
 static Path restore(Path dir,String name)throws IOException{
  if(!safeName(name))throw new IOException("Invalid backup name");Path source=dir.resolve("backups").resolve(name);if(!Files.isDirectory(source)||!Files.isRegularFile(source.resolve("lifetime.properties")))throw new IOException("Backup not found or incomplete");
  Path safety=dir.resolve("backups").resolve("pre-restore-"+System.currentTimeMillis());Files.createDirectories(safety);
  for(Path p:data(dir))Files.copy(p,safety.resolve(p.getFileName()));
  try{for(Path p:data(dir))Files.delete(p);for(Path p:data(source))Files.copy(p,dir.resolve(p.getFileName()),StandardCopyOption.REPLACE_EXISTING);}catch(IOException e){for(Path p:data(dir))Files.delete(p);for(Path p:data(safety))Files.copy(p,dir.resolve(p.getFileName()),StandardCopyOption.REPLACE_EXISTING);throw e;}
  return safety;
 }
}
