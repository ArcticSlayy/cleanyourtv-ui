package android.widget;
import android.content.Context;
import android.text.Editable;
/** Editable text boundary only; the dialog's production callbacks run unchanged. */
public class EditText extends TextView {
 public EditText(Context c){super(c);}
 public void setSingleLine(boolean value){} public void setHint(CharSequence text){} public void setImeOptions(int value){}
 @Override public Editable getText(){
  final String value=super.getText().toString();
  return (Editable) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{Editable.class},(p,m,a)->{
   if(m.getName().equals("toString"))return value;
   if(m.getName().equals("length"))return value.length();
   if(m.getName().equals("charAt"))return value.charAt((Integer)a[0]);
   if(m.getName().equals("subSequence"))return value.subSequence((Integer)a[0],(Integer)a[1]);
   throw new AssertionError("unexpected editable operation");
  });
 }
}
