package android.app;
import android.content.*;
import android.view.View;
/** Native dialog boundary; execute the production Search button callback. */
public class AlertDialog implements DialogInterface {
 public static Builder last;
 public boolean dismissed,shown;
 public void dismiss(){dismissed=true;} public void cancel(){dismissed=true;} public void show(){shown=true;}
 public static class Builder {
  public CharSequence title; public View view;
  public DialogInterface.OnClickListener positive;
  public final AlertDialog dialog=new AlertDialog();
  public Builder(Context c,int theme){last=this;}
  public Builder setTitle(CharSequence text){title=text;return this;}
  public Builder setView(View v){view=v;return this;}
  public Builder setPositiveButton(CharSequence text,DialogInterface.OnClickListener l){positive=l;return this;}
  public Builder setNegativeButton(CharSequence text,DialogInterface.OnClickListener l){return this;}
  public AlertDialog create(){return dialog;}
  public void search(){positive.onClick(dialog,-1);}
 }
}
