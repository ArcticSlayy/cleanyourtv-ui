package android.app;
import android.content.Context;
import android.content.DialogInterface;
/** Captures native dialog choices only; does not create a window. */
public class AlertDialog implements DialogInterface {
 public static Builder last;public boolean dismissed;
 public void dismiss(){dismissed=true;}public void cancel(){dismissed=true;}
 public boolean isShowing(){return !dismissed;}
 public static final int BUTTON_POSITIVE=-1,BUTTON_NEGATIVE=-2;
 public static class Builder {
  public CharSequence title;public CharSequence[] labels;public int current;public DialogInterface.OnClickListener listener;
  public CharSequence message,positiveText,negativeText;public DialogInterface.OnClickListener positive,negative;public AlertDialog dialog;
  public Builder(Context c){last=this;}public Builder(Context c,int theme){last=this;}
  public Builder setTitle(CharSequence s){title=s;return this;}
  public Builder setMessage(CharSequence s){message=s;return this;}
  public Builder setPositiveButton(CharSequence s,DialogInterface.OnClickListener l){positiveText=s;positive=l;return this;}
  public Builder setNegativeButton(CharSequence s,DialogInterface.OnClickListener l){negativeText=s;negative=l;return this;}
  public void pressPositive(){if(positive!=null)positive.onClick(dialog,BUTTON_POSITIVE);dialog.dismiss();}
  public void pressNegative(){if(negative!=null)negative.onClick(dialog,BUTTON_NEGATIVE);dialog.dismiss();}
  public Builder setSingleChoiceItems(CharSequence[] a,int at,DialogInterface.OnClickListener l){labels=a;current=at;listener=l;return this;}
  public AlertDialog show(){dialog=new AlertDialog();return dialog;}
  public void choose(int i){listener.onClick(new AlertDialog(),i);}
 }
}
