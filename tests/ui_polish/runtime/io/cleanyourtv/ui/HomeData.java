package io.cleanyourtv.ui;
import android.content.Context;
/** Network/data service boundary, not the settings or frame logic under test. */
final class HomeData {
 interface Listener {void onData();}
 static final HomeData INSTANCE=new HomeData();
 static HomeData get(Context c){return INSTANCE;}
 void settingsChanged(){changes++;} static int changes;
 static class Weather {long sunrise,sunset;}
 final Weather weather=new Weather();boolean isNight(long now){return false;}
 boolean isNight(long now,String theme){return theme.equals("dark");}
 void addListener(Listener l){}void removeListener(Listener l){}void refreshIfStale(){}
}
