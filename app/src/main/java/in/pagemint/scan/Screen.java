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
    static final int WHITE=Color.WHITE, MINT=0xff92f4c7, PINE=0xff10392f;
    int BG, SURFACE, TEXT, SUB, GREEN, PALE, RED, BORDER, PRIMARY, ON_PRIMARY, BOARD;
    boolean dark;
    void palette(boolean night) {
        dark=night;
        BG=night?0xff0d1719:0xfff4f7f7;
        SURFACE=night?0xff1b292c:WHITE;
        TEXT=night?0xfff1f8f7:0xff122629;
        SUB=night?0xffaec3c1:0xff596e73;
        GREEN=night?MINT:0xff006953;
        PALE=night?0xff21473c:0xffd6f5e9;
        RED=night?0xffff9c98:0xffc63c44;
        BORDER=night?0xff314447:0xffdde7e6;
        BOARD=night?0xff132124:0xffdfe9e7;
        PRIMARY=night?MINT:0xff00745c;
        ON_PRIMARY=night?PINE:WHITE;
    }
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
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3065d9b0),previous,
                previous==null?round(WHITE,16,0):null));
        return v;
    }
    ImageView iconButton(int id,String title,Runnable r) {
        ImageView i=icon(id,TEXT);
        pad(i,13,13); i.setBackground(round(SURFACE,24,BORDER));
        return action(i,title,r);
    }
    LinearLayout button(String name,int symbol,boolean main,Runnable r) {
        LinearLayout v=row(); v.setBackground(round(main?PRIMARY:SURFACE,28,main?0:BORDER));
        int color=main?ON_PRIMARY:TEXT;
        if(symbol!=0) { v.addView(icon(symbol,color),lp(dp(21),dp(21))); gap(v,8); }
        TextView txt=label(name,16,color,true);
        txt.setMaxLines(1); txt.setAutoSizeTextTypeUniformWithConfiguration(11,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        v.addView(txt,lp(AUTO,dp(32))); pad(v,8,0);
        return action(v,name,r);
    }
    LinearLayout tool(String name,int symbol,int color,Runnable r) {
        LinearLayout v=col();
        v.addView(icon(symbol,color),lp(dp(23),dp(23)));
        gap(v,6);
        TextView caption=label(name,12,color,true);
        caption.setSingleLine();
        caption.setAutoSizeTextTypeUniformWithConfiguration(10,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        v.addView(caption,lp(FULL,dp(18)));
        return action(v,name,r);
    }
    LinearLayout header(String title,Runnable back,int id,String desc,Runnable end) {
        LinearLayout h=row();
        h.addView(iconButton(R.drawable.ic_back,"Back",back),lp(dp(48),dp(48)));
        h.addView(title(title,19,TEXT,CENTER),grow());
        h.addView(iconButton(id,desc,end),lp(dp(48),dp(48)));
        root.addView(h,lp(FULL,dp(68)));
        return h;
    }
    TextView title(String text,int size,int color,int gravity) {
        TextView t=label(text,size,color,true);
        t.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        t.setLetterSpacing(-.035f);
        t.setGravity(gravity);
        return t;
    }
    void systemBars() {
        Window w=getWindow();
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);
        if(Build.VERSION.SDK_INT>=30) {
            int style=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            WindowInsetsController controls=w.getInsetsController();
            if(controls!=null) controls.setSystemBarsAppearance(dark?0:style,style);
        } else {
            w.getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        frame.setBackgroundColor(BG);
    }
    // Use Android's dialog controls and keyboard handling in both appearances.
    AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this,dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);
    }
    AlertDialog present(AlertDialog.Builder b) { return present(b.create()); }
    AlertDialog present(AlertDialog a) {
        a.show();
        Window w=a.getWindow();
        if(w!=null) {
            w.setBackgroundDrawable(round(SURFACE,26,0));
            w.setLayout(Math.min(dp(462),getResources().getDisplayMetrics().widthPixels-dp(32)),AUTO);
            w.setGravity(Gravity.BOTTOM);
            WindowManager.LayoutParams params=w.getAttributes();
            params.y=dp(16); w.setAttributes(params);
        }
        for(int id:new int[]{-1,-2,-3}) {
            Button b=a.getButton(id);
            if(b!=null) {
                b.setTextColor(GREEN); b.setAllCaps(false);
                b.setTextSize(15);
            }
        }
        return a;
    }
    void setUp() {
        frame=new FrameLayout(this);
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
        systemBars();
    }
    void clear(int padding) {
        root.removeAllViews();
        int sides=Math.max(dp(padding),(getResources().getDisplayMetrics().widthPixels-dp(620))/2);
        root.setPadding(sides,0,sides,0);
        root.setBackgroundColor(BG); root.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
    }
    void toast(String message) { Toast.makeText(this,message,Toast.LENGTH_LONG).show(); }
    void info(String title,String body) {
        present(dialog().setTitle(title).setMessage(body).setPositiveButton("Got it",null));
    }
    void confirm(String title,String body,String yes,Runnable r) {
        AlertDialog a=present(dialog().setTitle(title).setMessage(body)
            .setNegativeButton("Cancel",null).setPositiveButton(yes,(d,i)->r.run()));
        a.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(RED);
    }
}
