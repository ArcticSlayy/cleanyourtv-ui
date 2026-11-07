package android.media.tv;import android.net.Uri;
public class TvContract {public static String lastInputId; public static Uri buildChannelUriForPassthroughInput(String id){lastInputId=id;return new Uri("test-passthrough:"+id);}}
