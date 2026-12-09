package android.content;

import android.content.res.Configuration;
import android.content.res.Resources;

public class Context {
    public Resources resources;
    public Resources getResources() { return resources; }
    public Context createConfigurationContext(Configuration c) { return this; }
}
