package android.media.tv;import java.util.*;
public class TvInputManager {public final Map<String,TvInputInfo> inputs=new HashMap<>();public int state=0;
 public java.util.List<TvInputInfo> getTvInputList(){return new java.util.ArrayList<>(inputs.values());}
 public TvInputInfo getTvInputInfo(String id){return inputs.get(id);}public int getInputState(String id){return state;}
}
