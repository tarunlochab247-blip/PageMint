package in.pagemint.scan;

import org.json.*;
import java.io.File;

final class Page {
    final File file;
    final float[] corners;
    final int turns;
    final boolean ink;
    Page(File file) { this(file,full(),0,false); }
    Page(File f,float[] c,int r,boolean b) {
        file=f; corners=c.clone(); turns=(r+4)%4; ink=b;
    }
    static float[] full() { return new float[]{0,0,1,0,1,1,0,1}; }
    Page rotate() { return new Page(file,corners,turns+1,ink); }
    Page filter() { return new Page(file,corners,turns,!ink); }
    Page crop(float[] c) { return new Page(file,c,turns,ink); }
    JSONObject json() throws JSONException {
        JSONArray pts=new JSONArray();
        for(float f:corners) pts.put((double)f);
        return new JSONObject().put("file",file.getName()).put("points",pts)
                .put("rotation",turns).put("ink",ink);
    }
    static Page read(File dir,JSONObject j) throws JSONException {
        String name=j.getString("file");
        if(!name.matches("[0-9a-f-]{36}\\.jpg")) throw new JSONException("Invalid page");
        float[] c=full();
        for(int i=0;i<8;i++) c[i]=(float)j.getJSONArray("points").getDouble(i);
        return new Page(new File(dir,name),c,j.getInt("rotation"),j.getBoolean("ink"));
    }
}
