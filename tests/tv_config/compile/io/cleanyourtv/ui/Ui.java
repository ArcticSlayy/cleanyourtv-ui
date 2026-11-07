package io.cleanyourtv.ui;
final class Ui {
    static String effective;
    static int calls;
    static void applyLanguage() { effective = Prefs.language(); calls++; }
}
