package android.util;
public class Log { public static final java.util.List<String> messages=new java.util.ArrayList<>();public static int w(String tag,String message){messages.add(message);return 0;} public static int i(String tag,String message){messages.add(message);return 0;} }
