package android.content.pm;
import android.content.ComponentName;
public final class PackageManager {
    public boolean google = true;
    public ServiceInfo getServiceInfo(ComponentName name, int flags) throws NameNotFoundException {
        if(!google) throw new NameNotFoundException(); return new ServiceInfo();
    }
    public static class NameNotFoundException extends Exception {}
}
