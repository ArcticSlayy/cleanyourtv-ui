package android.content;
/** Android component value boundary, not the production enrollment classifier. */
public class ComponentName {
 private final String pkg,cls;
 public ComponentName(){this("", "");}
 public ComponentName(String p,String c){pkg=p;cls=c;}
 public static ComponentName unflattenFromString(String s){int at=s.indexOf('/');if(at<0||at+1>=s.length())return null;String p=s.substring(0,at),c=s.substring(at+1);return new ComponentName(p,c.startsWith(".")?p+c:c);}
 public String getPackageName(){return pkg;}public String getClassName(){return cls;}
 public boolean equals(Object o){return o instanceof ComponentName&&pkg.equals(((ComponentName)o).pkg)&&cls.equals(((ComponentName)o).cls);}
 public int hashCode(){return pkg.hashCode()*31+cls.hashCode();}
}
