package io.cleanyourtv.ui;import android.content.Context;
/** Network recommendation boundary. */
final class Recs {
 interface Listener{void onRecs();} void addListener(Listener l){}void removeListener(Listener l){}void refreshIfStale(){}
 static boolean key;static boolean hasKey(Context c){return key;}
 static final class Pick {int id;String kind,title,backdrop,meta="",app,pkg;boolean detailed;}
 Backdrop testBackdrop;
 Backdrop backdrop(Pick p){return testBackdrop;}
}
