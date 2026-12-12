package in.pagemint.scan;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Scalable empty-state illustration. */
final class PaperArt extends View {
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path hills=new Path(),hill=new Path(),corner=new Path();
    PaperArt(Context c) { super(c); setLayerType(LAYER_TYPE_SOFTWARE,null); }
    void fill(int color) { p.setStyle(Paint.Style.FILL); p.setColor(color); }
    void line(int color,float width) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(width); p.setColor(color);
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
    }
    void sparkle(Canvas c,int x,int y,int r) {
        fill(0xff15a485);
        Path s=new Path();
        s.moveTo(x,y-r); s.quadTo(x,y,x+r,y); s.quadTo(x,y,x,y+r);
        s.quadTo(x,y,x-r,y); s.quadTo(x,y,x,y-r); c.drawPath(s,p);
    }
    @Override protected void onDraw(Canvas c) {
        float scale=Math.min(getWidth()/310f,getHeight()/260f);
        c.translate(getWidth()/2f,getHeight()/2f);
        c.scale(scale,scale);
        fill(0xffe0f4eb);
        c.drawCircle(0,0,111,p);
        fill(0xffb5ded0);
        for(int x=-144;x<=144;x+=12) for(int y=-108;y<=108;y+=12)
            if(x*x+y*y<20400 && x*x+y*y>6700) c.drawCircle(x,y,1.15f,p);
        c.save(); c.rotate(-11);
        fill(0xff8cdcc0); c.drawRoundRect(-74,-82,58,92,10,10,p);
        c.restore();
        c.save(); c.rotate(7);
        p.setShadowLayer(13,1,7,0x2920463e);
        fill(Color.WHITE); c.drawRoundRect(-61,-87,70,86,9,9,p);
        p.clearShadowLayer();
        fill(0xff154a41); c.drawRoundRect(-44,-67,10,-59,3,3,p);
        fill(0xffc7dcd6); c.drawRoundRect(-44,-51,42,-47,2,2,p);
        fill(0xffd9f3ea); c.drawRoundRect(-44,-35,52,15,4,4,p);
        fill(0xffffba55); c.drawCircle(31,-21,7,p);
        hills.reset(); hills.moveTo(-44,6); hills.lineTo(-16,-21); hills.lineTo(20,15);
        hills.lineTo(-40,15); hills.quadTo(-44,15,-44,11); hills.close();
        fill(0xff6ac8ac); c.drawPath(hills,p);
        hill.reset(); hill.moveTo(-6,15); hill.lineTo(19,-7); hill.lineTo(52,10);
        hill.quadTo(52,15,48,15); hill.close(); fill(0xff12927b); c.drawPath(hill,p);
        fill(0xffb2cbc5);
        for(int i=0;i<3;i++) c.drawRoundRect(-44,29+12*i,i==2?12:52,33+12*i,2,2,p);
        c.restore();
        line(0xff087b63,3.5f);
        for(int i=0;i<4;i++) {
            c.save(); c.scale(i%2==0?1:-1,i<2?1:-1);
            corner.reset();
            corner.moveTo(-92,-68); corner.lineTo(-92,-87);
            corner.quadTo(-92,-96,-83,-96); corner.lineTo(-64,-96);
            c.drawPath(corner,p); c.restore();
        }
        p.setShadowLayer(6,0,1,0x7739e6b3);
        line(0xff00be88,3.4f); c.drawLine(-104,5,104,5,p);
        p.clearShadowLayer(); sparkle(c,114,-66,11); sparkle(c,-124,36,8);
    }
}
