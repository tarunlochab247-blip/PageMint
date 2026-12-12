package in.pagemint.scan;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

final class CropView extends View {
    final float density=getResources().getDisplayMetrics().density;
    final RectF image=new RectF();
    final Path polygon=new Path();
    final Bitmap bitmap;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    float[] corners;
    int handle=-1;
    CropView(Context c,Bitmap b,float[] original) {
        super(c);
        bitmap=b; corners=original.clone();
        setContentDescription("Drag a circular handle to each corner of the document");
    }
    float x(int i) { return image.left+corners[i]*image.width(); }
    float y(int i) { return image.top+corners[i+1]*image.height(); }
    @Override protected void onDraw(Canvas c) {
        int w=getWidth(),h=getHeight();
        float scale=Math.min((w-42*density)/bitmap.getWidth(),(h-42*density)/bitmap.getHeight());
        if(scale<=0) return;
        float dx=bitmap.getWidth()*scale/2f,dy=bitmap.getHeight()*scale/2f;
        image.set(w/2f-dx,h/2f-dy,w/2f+dx,h/2f+dy);
        paint.setColor(Color.WHITE);
        c.drawBitmap(bitmap,null,image,paint);
        polygon.reset();
        polygon.moveTo(x(0),y(0));
        for(int i=2;i<8;i+=2) polygon.lineTo(x(i),y(i));
        polygon.close();
        c.save();
        c.clipRect(image); c.clipOutPath(polygon); c.drawColor(0x9a0c2623); c.restore();
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xff00bd88); paint.setStrokeWidth(2.4f*density);
        c.drawPath(polygon,paint);
        paint.setStyle(Paint.Style.FILL);
        for(int i=0;i<8;i+=2) {
            paint.setColor(0xff06775f);
            c.drawCircle(x(i),y(i),(i==handle?14:10)*density,paint);
            paint.setColor(Color.WHITE);
            c.drawCircle(x(i),y(i),(i==handle?10:7)*density,paint);
        }
    }
    static boolean valid(float[] p) {
        for(int i=0;i<8;i+=2) {
            int j=(i+2)%8,k=(i+4)%8;
            float dx=p[j]-p[i],dy=p[j+1]-p[i+1];
            if(dx*(p[k+1]-p[j+1])-dy*(p[k]-p[j])<0.008f) return false;
        }
        return true;
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float u=e.getX(),v=e.getY();
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                float distance=42*density;
                for(int i=0;i<8;i+=2) {
                    float d=(float)Math.hypot(x(i)-u,y(i)-v);
                    if(d<distance) { distance=d; handle=i; }
                }
                invalidate();
                return handle!=-1;
            case MotionEvent.ACTION_MOVE:
                if(handle<0) return false;
                float[] next=corners.clone();
                next[handle]=Math.max(0,Math.min(1,(u-image.left)/image.width()));
                next[handle+1]=Math.max(0,Math.min(1,(v-image.top)/image.height()));
                if(valid(next)) { corners=next; invalidate(); }
                return true;
            default:
                handle=-1; invalidate(); return true;
        }
    }
    // Estimate four corners of light paper on a darker desk. The user always confirms.
    boolean detect() {
        int n=120;
        Bitmap sample=Bitmap.createScaledBitmap(bitmap,n,n,true);
        int[] raw=new int[n*n];
        sample.getPixels(raw,0,n,0,0,n,n);
        if(sample!=bitmap) sample.recycle();
        int outer=0,inner=0,border=0,center=0;
        for(int i=0;i<raw.length;i++) {
            int x=i%n,y=i/n;
            int l=(Color.red(raw[i])*3+Color.green(raw[i])*6+Color.blue(raw[i]))/10;
            raw[i]=l;
            if(x<3||y<3||x>=n-3||y>=n-3) { outer+=l; border++; }
            if(x>35&&x<85&&y>35&&y<85) { inner+=l; center++; }
        }
        int dark=outer/border,light=inner/center;
        if(light-dark<32) return false;
        int threshold=(dark+light)/2;
        int[] best={-1000,-1000,-1000,-1000};
        float[] pts=Page.full();
        int hits=0;
        for(int y=1;y<n-1;y++) for(int x=1;x<n-1;x++) {
            int idx=y*n+x;
            if(raw[idx]<threshold || raw[idx+1]<threshold || raw[idx-1]<threshold
                || raw[idx-n]<threshold || raw[idx+n]<threshold) continue;
            hits++;
            int[] score={-x-y,x-y,x+y,y-x};
            for(int k=0;k<4;k++) if(score[k]>best[k]) {
                best[k]=score[k];
                pts[2*k]=Math.max(0f,Math.min(1f,(x+((k==0||k==3)?-2:3))/(float)n));
                pts[2*k+1]=Math.max(0f,Math.min(1f,(y+(k<2?-2:3))/(float)n));
            }
        }
        if(hits<1800 || !valid(pts)) return false;
        corners=pts; invalidate(); return true;
    }
}
