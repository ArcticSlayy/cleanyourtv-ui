package io.cleanyourtv.ui;
/** Accessibility service boundary; HomeView's actual a11y item/focus methods run. */
final class Spoken extends android.view.accessibility.AccessibilityNodeProvider {
 interface Source {void items(java.util.List<Integer> out);String text(int id);boolean bounds(int id,android.graphics.Rect out);int focused();void focus(int id);void click(int id);}
 final Source source;Spoken(){source=null;}Spoken(android.view.View v,Source s){source=s;}
 void focusMoved(){}void readAgain(){}boolean keyClick(){return true;}
}
