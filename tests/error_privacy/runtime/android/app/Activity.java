package android.app;
import android.content.*;
import android.view.View;
import java.io.File;
/** Host Activity boundary, including the actual two-argument launch overload. */
public class Activity extends Context {
 public Context base; public View content; public boolean finished;
 public SharedPreferences getSharedPreferences(String n,int m){return base.getSharedPreferences(n,m);}
 public File getFilesDir(){return base.getFilesDir();}
 protected void onCreate(android.os.Bundle b){} protected void onResume(){}
 public void setContentView(View v){content=v;} public View getCurrentFocus(){return View.focused;}
 public void finish(){finished=true;} public void onBackPressed(){finish();}
 public android.content.res.Resources getResources(){return new android.content.res.Resources();}
 public void startActivity(Intent i,android.os.Bundle options){startActivity(i);}
}
