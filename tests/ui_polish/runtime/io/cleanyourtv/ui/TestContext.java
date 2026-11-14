package io.cleanyourtv.ui;
import android.content.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
/** Disk-backed fake of the Android SharedPreferences boundary, not of Prefs. */
final class TestContext extends Context {
 private final File dir;
 TestContext(File dir) {this.dir=dir;dir.mkdirs();}
 public File getFilesDir(){return dir;}
 public SharedPreferences getSharedPreferences(String name,int mode) {
  File f=new File(dir,name+".properties"); Properties p=new Properties();
  try {if(f.isFile()) try(InputStream in=new FileInputStream(f)){p.load(in);}} catch(IOException e){throw new AssertionError(e);}
  InvocationHandler editor=(obj,m,args)->{
   String n=m.getName();
   if(n.equals("putString")&&args[1]==null){p.remove(args[0]);return obj;} // Android putString(null) removes the key.
   if(n.equals("putBoolean")||n.equals("putString")||n.equals("putInt")||n.equals("putLong")){p.setProperty((String)args[0],String.valueOf(args[1]));return obj;}
   if(n.equals("clear")){p.clear();return obj;}
   if(n.equals("remove")){p.remove(args[0]);return obj;}
   if(n.equals("apply")||n.equals("commit")){try(OutputStream out=new FileOutputStream(f)){p.store(out,"");} return n.equals("commit")?true:null;}
   throw new AssertionError("Unexpected editor call "+n);
  };
  return (SharedPreferences)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{SharedPreferences.class},(obj,m,args)->{
   String n=m.getName();
   if(n.equals("getInt")) return p.containsKey(args[0])?Integer.parseInt(p.getProperty((String)args[0])):args[1];
   if(n.equals("getLong")) return p.containsKey(args[0])?Long.parseLong(p.getProperty((String)args[0])):args[1];
   if(n.equals("getBoolean")) return p.containsKey(args[0])?Boolean.parseBoolean(p.getProperty((String)args[0])):args[1];
   if(n.equals("getString")) return p.getProperty((String)args[0],(String)args[1]);
   if(n.equals("edit")) return Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{SharedPreferences.Editor.class},editor);
   if(n.equals("getAll")) return new HashMap<Object,Object>(p);
   throw new AssertionError("Unexpected preferences call "+n);
  });
 }
}
