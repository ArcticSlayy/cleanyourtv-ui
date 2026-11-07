package android.app;
import android.content.Context;
import android.content.DialogInterface;
/** Captures native dialog choices only; does not create a window. */
public class AlertDialog implements DialogInterface {
 public static Builder last;public boolean dismissed;
 public void dismiss(){dismissed=true;}public void cancel(){dismissed=true;}
 public static class Builder {
  public CharSequence title;public CharSequence[] labels;public int current;public DialogInterface.OnClickListener listener;
  public Builder(Context c,int theme){last=this;}
  public Builder setTitle(CharSequence s){title=s;return this;}
  public Builder setSingleChoiceItems(CharSequence[] a,int at,DialogInterface.OnClickListener l){labels=a;current=at;listener=l;return this;}
  public AlertDialog show(){return new AlertDialog();}
  public void choose(int i){listener.onClick(new AlertDialog(),i);}
 }
}
