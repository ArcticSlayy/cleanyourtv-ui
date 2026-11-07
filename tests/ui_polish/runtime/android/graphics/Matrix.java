package android.graphics;
/** Android matrix boundary; records geometry but does not render pixels. */
public class Matrix {
 public float sx, sy, tx, ty;
 public Matrix(){}
 public void setScale(float x,float y){sx=x;sy=y;}
 public boolean postTranslate(float x,float y){tx=x;ty=y;return true;}
}
