package in.pagemint.scan;

import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

abstract class Screen extends Activity {
    static final int BG=0xfff7f8f5, WHITE=Color.WHITE, TEXT=0xff152e29, SUB=0xff57706a,
        GREEN=0xff00765e, PALE=0xffddf3e9, RED=0xffb53932, BORDER=0xffd8e3dd;
    static final int FULL=-1,AUTO=-2,CENTER=Gravity.CENTER,LEFT=Gravity.START|Gravity.CENTER_VERTICAL;
    LinearLayout root;
    FrameLayout frame;
    int dp(float n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    LinearLayout.LayoutParams lp(int w,int h) { return new LinearLayout.LayoutParams(w,h); }
    LinearLayout.LayoutParams grow() { return new LinearLayout.LayoutParams(0,FULL,1); }
    LinearLayout.LayoutParams fill() { return new LinearLayout.LayoutParams(FULL,0,1); }
    FrameLayout.LayoutParams box(int w,int h,int g) { return new FrameLayout.LayoutParams(w,h,g); }
    void pad(View v,int x,int y) { v.setPadding(dp(x),dp(y),dp(x),dp(y)); }
    void gap(LinearLayout l,int n) {
        boolean vertical=l.getOrientation()==LinearLayout.VERTICAL;
        l.addView(new Space(this),vertical?lp(1,dp(n)):lp(dp(n),1));
    }
    LinearLayout group(boolean vertical) {
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        v.setGravity(CENTER);
        return v;
    }
    LinearLayout row() { return group(false); }
    LinearLayout col() { return group(true); }
    GradientDrawable round(int color,int r,int border) {
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color); shape.setCornerRadius(dp(r));
        if(border!=0) shape.setStroke(Math.max(1,dp(1)),border);
        return shape;
    }
    TextView label(String value,int size,int color,boolean bold) {
        TextView v=new TextView(this);
        v.setText(value); v.setTextSize(size); v.setTextColor(color);
        v.setTypeface(Typeface.create("sans-serif"+(bold?"-medium":""),Typeface.NORMAL));
        v.setGravity(CENTER); v.setIncludeFontPadding(false);
        return v;
    }
    TextView single(String value,int size,int color,boolean bold) {
        TextView v=label(value,size,color,bold);
        v.setGravity(LEFT); v.setSingleLine(); v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }
    ImageView icon(int id,int color) {
        ImageView i=new ImageView(this);
        i.setImageResource(id); if(color!=0) i.setColorFilter(color);
        return i;
    }
    <V extends View> V action(V v,String title,Runnable r) {
        v.setContentDescription(title); v.setFocusable(true);
        v.setOnClickListener(t->r.run());
        Drawable previous=v.getBackground();
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x251c8d72),previous,
                previous==null?round(WHITE,16,0):null));
        return v;
    }
    ImageView iconButton(int id,String title,Runnable r) {
        ImageView i=icon(id,TEXT);
        pad(i,12,12);
        return action(i,title,r);
    }
    LinearLayout button(String name,int symbol,boolean main,Runnable r) {
        LinearLayout v=row(); v.setBackground(round(main?GREEN:WHITE,17,main?0:BORDER));
        int color=main?WHITE:GREEN;
        if(symbol!=0) { v.addView(icon(symbol,color),lp(dp(21),dp(21))); gap(v,8); }
        TextView txt=label(name,16,color,true);
        txt.setMaxLines(1); txt.setAutoSizeTextTypeUniformWithConfiguration(11,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        v.addView(txt,lp(AUTO,dp(32))); pad(v,8,0);
        return action(v,name,r);
    }
    LinearLayout tool(String name,int symbol,int color,Runnable r) {
        LinearLayout v=col();
        v.addView(icon(symbol,color),lp(dp(23),dp(23)));
        gap(v,6); v.addView(label(name,12,color,true),lp(FULL,AUTO));
        return action(v,name,r);
    }
    LinearLayout header(String title,Runnable back,int id,String desc,Runnable end) {
        LinearLayout h=row();
        h.addView(iconButton(R.drawable.ic_back,"Back",back),lp(dp(48),dp(48)));
        h.addView(label(title,18,TEXT,true),grow());
        h.addView(iconButton(id,desc,end),lp(dp(48),dp(48)));
        root.addView(h,lp(FULL,dp(58)));
        return h;
    }
    void setUp() {
        frame=new FrameLayout(this);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        frame.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=30) {
            getWindow().setDecorFitsSystemWindows(false);
            frame.setOnApplyWindowInsetsListener((v,i)-> {
                Insets safe=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(safe.left,safe.top,safe.right,safe.bottom);
                return i;
            });
        }
        root=col();
        frame.addView(root,box(FULL,FULL,CENTER));
        setContentView(frame);
    }
    void clear(int padding) {
        root.removeAllViews(); pad(root,padding,0);
        root.setBackgroundColor(BG); root.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
    }
    void toast(String message) { Toast.makeText(this,message,Toast.LENGTH_LONG).show(); }
    void info(String title,String body) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("Got it",null).show();
    }
    void confirm(String title,String body,String yes,Runnable r) {
        AlertDialog a=new AlertDialog.Builder(this).setTitle(title).setMessage(body)
            .setNegativeButton("Cancel",null).setPositiveButton(yes,(d,i)->r.run()).show();
        a.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(RED);
    }
}
