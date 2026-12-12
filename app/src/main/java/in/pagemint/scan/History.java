package in.pagemint.scan;

import android.content.SharedPreferences;
import android.net.Uri;
import org.json.*;
import java.util.*;

final class History {
    final Uri uri;
    final String name;
    final int count;
    final long time;
    History(Uri uri,String name,int count,long time) {
        this.uri=uri; this.name=name; this.count=count; this.time=time;
    }
    static List<History> read(SharedPreferences prefs) {
        List<History> list=new ArrayList<>();
        try {
            JSONArray entries=new JSONArray(prefs.getString("recent","[]"));
            for(int i=0;i<entries.length();i++) {
                JSONObject o=entries.getJSONObject(i);
                list.add(new History(Uri.parse(o.getString("uri")),o.getString("name"),o.getInt("count"),o.getLong("time")));
            }
        } catch(JSONException ignored) { }
        return list;
    }
    static String encode(List<History> entries) {
        JSONArray a=new JSONArray();
        try {
            for(History h:entries) {
                if(a.length()>=40) break;
                a.put(new JSONObject().put("uri",h.uri.toString()).put("name",h.name)
                        .put("count",h.count).put("time",h.time));
            }
        } catch(JSONException e) { throw new IllegalArgumentException(e); }
        return a.toString();
    }
}
