package android.text;
public class TextUtils {
 public enum TruncateAt {START, MIDDLE, END, MARQUEE}
 public static CharSequence ellipsize(CharSequence text,TextPaint paint,float width,TruncateAt where){return text;}
}
