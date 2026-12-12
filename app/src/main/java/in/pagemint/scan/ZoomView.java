package in.pagemint.scan;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.ImageView;

final class ZoomView extends ImageView {
    private float zoom=1,x,y,lx,ly;
    private final ScaleGestureDetector pinch;
    private final GestureDetector tap;
    ZoomView(Context c) {
        super(c); setScaleType(ScaleType.MATRIX);
        pinch=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector s) {
                change(zoom*s.getScaleFactor(),s.getFocusX(),s.getFocusY()); return true;
            }
        });
        tap=new GestureDetector(c,new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onDoubleTap(MotionEvent e) {
                change(zoom>1.05?1:2.5f,e.getX(),e.getY()); return true;
            }
        });
    }
    private void change(float z,float fx,float fy) {
        float next=Math.max(1,Math.min(5,z));
        x=(x+getWidth()/2f-fx)*next/zoom+fx-getWidth()/2f;
        y=(y+getHeight()/2f-fy)*next/zoom+fy-getHeight()/2f;
        zoom=next; fit();
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh) { super.onSizeChanged(w,h,ow,oh); fit(); }
    @Override public void setImageBitmap(Bitmap b) { super.setImageBitmap(b); fit(); }
    void fit() {
        if(getDrawable()==null||getWidth()==0) return;
        float iw=getDrawable().getIntrinsicWidth(),ih=getDrawable().getIntrinsicHeight();
        float k=zoom*Math.min(getWidth()/iw,getHeight()/ih);
        float dx=Math.max(0,(iw*k-getWidth())/2f),dy=Math.max(0,(ih*k-getHeight())/2f);
        x=Math.max(-dx,Math.min(dx,x)); y=Math.max(-dy,Math.min(dy,y));
        Matrix m=new Matrix(); m.setScale(k,k);
        m.postTranslate((getWidth()-iw*k)/2+x,(getHeight()-ih*k)/2+y);
        setImageMatrix(m);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e); tap.onTouchEvent(e);
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE && e.getPointerCount()==1 && !pinch.isInProgress()) {
            x+=e.getX()-lx; y+=e.getY()-ly; fit();
        }
        lx=e.getX(); ly=e.getY(); return true;
    }
}
