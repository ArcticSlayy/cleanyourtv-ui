package io.cleanyourtv.ui;
import java.util.Calendar;
import java.util.TimeZone;
import static io.cleanyourtv.ui.BehaviorTest.*;
/** Real HomeData and Shaders; bypass construction so no service/executor/source activity. */
public final class NightPreviewTest {
 public static void main(String[] args)throws Exception {
  TimeZone.setDefault(TimeZone.getTimeZone("UTC"));init(new java.io.File(args[0]));
  HomeData data=(HomeData)allocate(HomeData.class);set(data,"weather",new HomeData.Weather());
  Calendar c=Calendar.getInstance();c.clear();c.set(2026,0,1,12,0);long day=c.getTimeInMillis();c.set(Calendar.HOUR_OF_DAY,23);long night=c.getTimeInMillis();
  for(String stored:new String[]{"dark","light","auto"}){Prefs.setTheme(stored);int version=Prefs.version;
   check(!data.isNight(day,"auto")&&data.isNight(night,"auto"),"auto preview follows clock, not stored theme");
   check(data.isNight(day,"dark")&&!data.isNight(night,"light"),"explicit preview theme ignores stored theme");
   check(data.isNight(day)==stored.equals("dark"),"existing Home path unchanged");
   check(Prefs.version==version&&Prefs.theme().equals(stored),"preview never overrides global Prefs");
  }
  System.out.println("PASS night_rule");
 }
}
