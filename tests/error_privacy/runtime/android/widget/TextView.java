package android.widget;
import android.view.View; import android.content.Context;
public class TextView extends View {
 private CharSequence text="";
 public TextView(Context c){super(c);}
 public void setText(CharSequence value){text=value;} public CharSequence getText(){return text;}
 public interface OnEditorActionListener {boolean onEditorAction(TextView v,int action,android.view.KeyEvent event);}
 public OnEditorActionListener editorAction;
 public void setOnEditorActionListener(OnEditorActionListener listener){editorAction=listener;}
}
