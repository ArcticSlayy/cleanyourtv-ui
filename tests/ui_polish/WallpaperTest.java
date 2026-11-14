package io.cleanyourtv.ui;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import android.graphics.*;
import static io.cleanyourtv.ui.BehaviorTest.*;
public final class WallpaperTest {
 static Object wallpaper() throws Exception {try {Class<?> t=Class.forName("io.cleanyourtv.ui.HomeWallpaper");java.lang.reflect.Constructor<?> c=t.getDeclaredConstructor();c.setAccessible(true);return c.newInstance();}catch(ClassNotFoundException e){throw new AssertionError("Missing Home wallpaper production renderer",e);}}
 static void config(TestContext c,String json)throws Exception{File d=TvConfig.dir(c);d.mkdirs();Files.write(new File(d,"config.json").toPath(),json.getBytes("UTF-8"));check(TvConfig.apply(c),"wallpaper config accepted");}
 static void open(Object w,TestContext c)throws Exception{call(w.getClass(),w,"open",new Class<?>[]{android.content.Context.class,int.class,int.class},c,1920,1080);}
 static boolean draw(Object w,Canvas c)throws Exception{return (Boolean)call(w.getClass(),w,"draw",new Class<?>[]{Canvas.class},c);}
 static void png(File d,String name,int width,int height)throws Exception{d.mkdirs();java.awt.image.BufferedImage img=new java.awt.image.BufferedImage(width,height,java.awt.image.BufferedImage.TYPE_INT_ARGB);javax.imageio.ImageIO.write(img,"png",new File(d,name));}
 public static void main(String[] a)throws Exception {
  File d=new File(a[1]);init(d);TestContext c=new TestContext(d);Object w=wallpaper();File pushed=TvConfig.dir(c);
  try {
  if(a[0].equals("defaults")){
   open(w,c);Canvas out=new Canvas();check(!draw(w,out)&&out.draws==0,"absent config leaves existing Home background untouched");
   config(c,"{\"wallpaper\":\"unknown\",\"wallpaper_fit\":\"unknown\"}");open(w,c);check(!draw(w,out),"unknown mode is safely Off");
  } else if(a[0].equals("valid")) {
   png(pushed,"one.png",2400,1200);config(c,"{\"wallpaper\":true,\"wallpaper_pictures\":[\"one.png\"],\"wallpaper_dim\":60,\"wallpaper_fit\":\"fit\"}");
   open(w,c);Bitmap b=(Bitmap)get(w,"image");check(b!=null&&b.getWidth()<=1920&&b.getHeight()<=1080,"sampled to display bound before allocation");
   Canvas out=new Canvas();check(draw(w,out)&&out.draws>0,"valid picture used");check(out.colors.contains(0x99000000),"configured 60 percent dim drawn");
   RectF rect=(RectF)get(w,"destination");check(rect.left>=0&&rect.top>=0&&rect.right<=1920&&rect.bottom<=1080,"fit contains without stretching");
   HomeView home=(HomeView)allocate(HomeView.class);set(home,"wallpaper",w);Canvas homeOut=new Canvas();call(HomeView.class,home,"drawSky",new Class<?>[]{Canvas.class},homeOut);check(homeOut.colors.equals(out.colors.subList(0,2)),"real Home sky routes to personal bitmap before default background");
   check((Float)invoke(home,"dark")==1f,"existing light text tone used for legibility without modifying theme");
   int decodes=BitmapFactory.decodes;for(int i=0;i<20;i++)draw(w,out);check(BitmapFactory.decodes==decodes,"draw never decodes");
  } else if(a[0].equals("invalid")) {
   pushed.mkdirs();Files.write(new File(pushed,"bad.png").toPath(),new byte[]{1,2,3});config(c,"{\"wallpaper\":true,\"wallpaper_pictures\":[\"bad.png\",\"missing.png\"]}");
   open(w,c);check(!draw(w,new Canvas()),"corrupt falls back");int corruptDecodes=BitmapFactory.decodes;call(w.getClass(),w,"close",new Class<?>[0]);open(w,c);check(!draw(w,new Canvas())&&BitmapFactory.decodes==corruptDecodes,"failed image not retried until input changes");
   call(Prefs.class,null,"setWallpaperIndex",new Class<?>[]{int.class},1);open(w,c);check(!draw(w,new Canvas())&&BitmapFactory.decodes==corruptDecodes,"missing file falls back before decoder");
   for(String name:new String[]{"../one.png","config.json","remote.json","a/b.png"}) {config(c,"{\"wallpaper_pictures\":[\""+name+"\"]}");check(((String)pref("wallpaperPictures")).isEmpty(),"PNG leaves only");}
   byte[] huge=new byte[24];new java.util.Random(1).nextBytes(huge);java.nio.ByteBuffer h=java.nio.ByteBuffer.wrap(huge);h.putLong(0x89504e470d0a1a0aL);h.putInt(13);h.putInt(0x49484452);h.putInt(100000);h.putInt(100000);Files.write(new File(pushed,"huge.png").toPath(),huge);config(c,"{\"wallpaper_pictures\":[\"huge.png\"]}");int before=BitmapFactory.decodes;open(w,c);check(!draw(w,new Canvas())&&BitmapFactory.decodes==before,"oversized header rejected before decoder allocation");
  } else if(a[0].equals("release")) {
   png(pushed,"one.png",16,9);config(c,"{\"wallpaper\":true,\"wallpaper_pictures\":[\"one.png\"]}");open(w,c);Bitmap b=(Bitmap)get(w,"image");
   call(Prefs.class,null,"setWallpaper",new Class<?>[]{boolean.class},false);open(w,c);check(get(w,"image")==null&&!draw(w,new Canvas()),"Off releases ownership and stops drawing");
   // RenderThread may still hold the previous frame: drop references, do not eagerly recycle displayed software bitmaps.
   check(!b.isRecycled(),"release is safe for a queued hardware frame");
  } else if(a[0].equals("rotation")) {
   png(pushed,"one.png",16,9);png(pushed,"two.png",9,16);config(c,"{\"wallpaper\":true,\"wallpaper_pictures\":[\"one.png\",\"two.png\"],\"wallpaper_rotate\":true}");
   open(w,c);check(((String)get(w,"selected")).equals("one.png"),"first open selects first");open(w,c);check(((String)get(w,"selected")).equals("one.png"),"duplicate open while visible does not rotate");
   call(w.getClass(),w,"close",new Class<?>[0]);for(int i=0;i<3;i++)check(!draw(w,new Canvas()),"hidden Home never draws or rotates");open(w,c);check(((String)get(w,"selected")).equals("two.png"),"next Home open advances once");
   String saved=((String)pref("wallpaperPictures"));Files.write(new File(pushed,"config.json").toPath(),"{\"wallpaper\":false,\"weather\":[]}".getBytes("UTF-8"));check(!TvConfig.apply(c)&&Boolean.TRUE.equals(pref("wallpaper"))&&((String)pref("wallpaperPictures")).equals(saved),"later rejection preserves complete wallpaper state");
  } else if(a[0].equals("settings")) {
   android.view.View.testContext=c;SettingsActivity activity=new SettingsActivity();activity.base=c;Object view=allocate(SettingsActivity.SettingsView.class);set(view,"activity",activity);set(view,"screen",0);set(view,"focus",11);set(view,"k",1f);set(view,"focusBox",new RectF());
   RectF box=(RectF)call(view.getClass(),view,"rowBox",new Class<?>[]{int.class},11);check(box.bottom<=1000&&box.top>=186,"appended row scrolls into real Spoken geometry");
   invoke(view,"activate");android.app.AlertDialog.Builder dialog=android.app.AlertDialog.last;check(dialog.labels.length==6,"contained wallpaper controls remain short");
   dialog.choose(0);check(Boolean.TRUE.equals(pref("wallpaper")),"real toggle persists");
   android.app.AlertDialog.last.choose(2);check((Integer)pref("wallpaperDim")==80,"real dim control");android.app.AlertDialog.last.choose(3);check(pref("wallpaperFit").equals("fit"),"real fit control");
   png(pushed,"one.png",16,9);android.app.AlertDialog.last.choose(1);android.app.AlertDialog.last.choose(0);check(pref("wallpaperPictures").equals("one.png"),"real pushed PNG picker");
   android.app.AlertDialog.last.choose(5);check(Boolean.TRUE.equals(pref("wallpaperRotate")),"real rotation toggle");
  } else throw new AssertionError(a[0]);
  System.out.println("PASS "+a[0]);
  } finally {
   // Only this scenario's deliberately malformed fixtures; do not pollute root image-integrity discovery.
   if(a[0].equals("invalid")){Files.deleteIfExists(new File(pushed,"bad.png").toPath());Files.deleteIfExists(new File(pushed,"huge.png").toPath());}
  }
 }
}
