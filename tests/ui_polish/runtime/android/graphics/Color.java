package android.graphics;
/** Hex color parser at the Android boundary; no app color-selection policy here. */
public class Color {
 public static int parseColor(String value){
  if(value==null||!value.startsWith("#")||(value.length()!=7&&value.length()!=9))throw new IllegalArgumentException("hex color");
  try {return (int)Long.parseLong(value.substring(1),16)|(value.length()==7?0xFF000000:0);}
  catch(NumberFormatException e){throw new IllegalArgumentException(e);}
 }
}
