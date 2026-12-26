package in.pagemint.scan;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** The two small, resolution-independent illustrations used on the home screen. */
final class PaperArt extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final boolean folder;
    PaperArt(Context context,boolean folder) {
        super(context);
        this.folder=folder;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setLayerType(LAYER_TYPE_SOFTWARE,null);
    }
    private void solid(int color) {
        paint.setShader(null); paint.setStyle(Paint.Style.FILL); paint.setColor(color);
    }
    private void shade(int start,int end,int h) {
        solid(Color.WHITE);
        paint.setShader(new LinearGradient(-48,-h,40,h,start,end,Shader.TileMode.CLAMP));
    }
    private void line(int color,float width) {
        solid(color); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND);
    }
    private void star(Canvas c,int x,int y,int r,int color) {
        solid(color); path.reset(); path.moveTo(x,y-r);
        path.quadTo(x,y,x+r,y); path.quadTo(x,y,x,y+r);
        path.quadTo(x,y,x-r,y); path.quadTo(x,y,x,y-r); c.drawPath(path,paint);
    }
    @Override protected void onDraw(Canvas c) {
        float scale=folder?Math.min(getWidth()/180f,getHeight()/116f):Math.min(getWidth()/200f,getHeight()/220f);
        c.translate(getWidth()/2f,getHeight()/2f);
        c.scale(scale,scale);
        if(folder) folder(c); else scanner(c);
    }
    private void scanner(Canvas c) {
        solid(0x305ddec4);
        for(int x=-98;x<110;x+=12) for(int y=-106;y<=106;y+=12) c.drawCircle(x,y,1,paint);
        c.save(); c.rotate(-13);
        shade(0xff75e2ba,0xff168a76,80);
        c.drawRoundRect(-60,-69,46,73,10,10,paint); c.restore();
        c.save(); c.rotate(9);
        path.reset(); path.moveTo(-40,-77); path.lineTo(27,-77); path.lineTo(56,-48);
        path.lineTo(56,61); path.quadTo(56,71,46,71); path.lineTo(-40,71);
        path.quadTo(-50,71,-50,61); path.lineTo(-50,-67); path.quadTo(-50,-77,-40,-77);
        paint.setShadowLayer(12,0,8,0x5c001712); shade(0xffffffff,0xffccf9eb,70);
        c.drawPath(path,paint); paint.clearShadowLayer();
        path.reset(); path.moveTo(27,-77); path.lineTo(27,-55); path.quadTo(27,-48,34,-48);
        path.lineTo(56,-48); solid(0xff89e6c2); c.drawPath(path,paint);
        solid(0xff195846); c.drawRoundRect(-34,-57,9,-50,3,3,paint);
        solid(0xffb4dfd5); c.drawRoundRect(-34,-40,15,-36,2,2,paint);
        shade(0xff9be2d4,0xffc3efe2,24); c.drawRoundRect(-34,-24,40,17,5,5,paint);
        solid(0xffffbe60); c.drawCircle(23,-12,6,paint);
        path.reset(); path.moveTo(-34,10); path.lineTo(-13,-10); path.lineTo(16,17); path.lineTo(-29,17);
        path.quadTo(-34,17,-34,12); solid(0xff56ba9d); c.drawPath(path,paint);
        path.reset(); path.moveTo(-3,17); path.lineTo(19,-1); path.lineTo(40,12);
        path.quadTo(40,17,35,17); path.close(); solid(0xff0d876d); c.drawPath(path,paint);
        solid(0xff97cbbd);
        for(int i=0;i<3;i++) c.drawRoundRect(-34,28+10*i,i==2?9:40,32+10*i,2,2,paint);
        c.restore();
        for(int i=0;i<4;i++) {
            c.save(); c.scale(i%2==0?1:-1,i<2?1:-1);
            line(0xffaaf5ce,3); path.reset(); path.moveTo(-75,-59);
            path.lineTo(-75,-72); path.quadTo(-75,-82,-65,-82); path.lineTo(-52,-82);
            c.drawPath(path,paint); c.restore();
        }
        paint.setShadowLayer(10,0,1,0xff38fba8); line(0xff46eba8,5); c.drawLine(-87,8,89,8,paint);
        paint.clearShadowLayer(); line(0xffcaffda,1.4f); c.drawLine(-87,8,89,8,paint);
        star(c,73,-31,10,0xffc8f9cf); star(c,-77,37,6,0xff94eec4);
    }
    private void folder(Canvas c) {
        solid(0x186ec7a8); c.drawOval(-63,34,60,47,paint);
        c.save(); c.rotate(-6);
        shade(0xff69c9a3,0xff20967b,40); path.reset(); path.moveTo(-53,28); path.lineTo(-53,-23);
        path.quadTo(-53,-32,-44,-32); path.lineTo(-17,-32); path.lineTo(-8,-22);
        path.lineTo(37,-22); path.quadTo(46,-22,46,-12); path.lineTo(46,28); path.close(); c.drawPath(path,paint);
        c.restore(); c.save(); c.rotate(8);
        paint.setShadowLayer(7,0,3,0x30032f25); solid(Color.WHITE);
        c.drawRoundRect(-30,-46,34,24,6,6,paint); paint.clearShadowLayer();
        solid(0xff9adbc6); c.drawRoundRect(-20,-35,7,-30,2,2,paint);
        solid(0xffd2e8e3); c.drawRoundRect(-20,-24,22,-20,2,2,paint);
        c.restore();
        shade(0xffd2ffe5,0xff66ccae,36); path.reset(); path.moveTo(-50,29); path.lineTo(-52,-4);
        path.quadTo(-52,-11,-44,-11); path.lineTo(49,-11); path.quadTo(58,-11,55,-2);
        path.lineTo(46,29); path.quadTo(44,37,35,37); path.lineTo(-41,37);
        path.quadTo(-50,37,-50,29); c.drawPath(path,paint);
        line(0xffeffff8,3); c.drawLine(-10,4,11,4,paint);
        star(c,-69,-12,8,0xff56b89d); star(c,62,-31,10,0xff6cc9ad); star(c,73,12,5,0xffa69be9);
    }
}
