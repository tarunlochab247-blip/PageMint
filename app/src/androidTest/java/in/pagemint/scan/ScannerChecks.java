package in.pagemint.scan;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.view.inspector.WindowInspector;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * Framework-only integration test for an empty Android 11+ emulator.
 * Generates test images locally and intercepts camera launches in the test process.
 */
public final class ScannerChecks extends Instrumentation {
    private MainActivity activity;
    private SharedPreferences prefs;
    private volatile boolean cancel;
    private int picture;
    private volatile String cameraError;
    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }
    private void trace(String text) {
        Bundle b=new Bundle(); b.putString("check",text); sendStatus(1,b);
    }
    private void expect(boolean ok,String reason) { if(!ok) throw new AssertionError(reason); }
    private String draft() { return prefs.getString("draft","[]"); }
    private int size() {
        try { return new JSONArray(draft()).length(); } catch(JSONException e) { throw new RuntimeException(e); }
    }
    private void until(BooleanSupplier check,String reason) {
        long limit=SystemClock.uptimeMillis()+90000;
        while(!check.getAsBoolean()) {
            if(cameraError!=null) throw new AssertionError(cameraError);
            if(SystemClock.uptimeMillis()>limit) throw new AssertionError("Timed out during "+reason);
            SystemClock.sleep(200);
        }
    }
    private View find(View root,String name) {
        if(name.equals(root.getContentDescription())) return root;
        if(root instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)root;
            for(int i=0;i<group.getChildCount();i++) {
                View result=find(group.getChildAt(i),name);
                if(result!=null) return result;
            }
        }
        return null;
    }
    private void tap(String name) {
        boolean[] ok={false};
        runOnMainSync(()->{
            View v=find(activity.root,name);
            if(v!=null) ok[0]=v.performClick();
        });
        expect(ok[0],"Missing control "+name);
        trace("Tapped "+name);
    }
    private void positive() {
        boolean[] clicked={false};
        until(()->{
            runOnMainSync(()->{
                for(View v:WindowInspector.getGlobalWindowViews()) {
                    Button b=v.findViewById(android.R.id.button1);
                    if(b!=null && b.isShown()) { clicked[0]=b.performClick(); return; }
                }
            });
            return clicked[0];
        },"dialog");
        waitForIdleSync();
    }
    private void photograph(Uri destination,int index) throws IOException {
        Bitmap page=Bitmap.createBitmap(640,860,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(page);
        c.drawColor(0xff294b42);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE); c.drawRect(40,36,600,824,p);
        p.setColor(0xff00765e); p.setTextSize(20); p.setFakeBoldText(true);
        c.drawText("PAGEMINT     /     ANDROID",86,110,p);
        c.drawRect(86,133,554,136,p);
        p.setTextSize(34); p.setColor(0xff17352e);
        c.drawText(index==2?"Review your pages":"Capture a page",86,215,p);
        p.setFakeBoldText(false); p.setTextSize(23);
        String[] lines=index==2?new String[]{"Tap a thumbnail to select a page.","Retake replaces that photo in place.","Delete removes the selected page.","Save PDF keeps the pages in order."}
            :new String[]{"Place the paper on a dark surface.","Keep all four corners in the picture.","Hold the phone above the centre.","Use Crop to straighten the page."};
        for(int i=0;i<lines.length;i++) c.drawText(lines[i],86,302+64*i,p);
        p.setColor(0xffdff5eb); c.drawRect(86,570,554,678,p);
        p.setColor(0xff00765e); p.setFakeBoldText(true); p.setTextSize(22);
        c.drawText(index==2?"Save to Downloads / PageMint":"Add page for a longer document",106,632,p);
        p.setTextSize(18); c.drawText("SAMPLE    /    0"+index,86,775,p);
        try(OutputStream out=getTargetContext().getContentResolver().openOutputStream(destination)) {
            if(out==null || !page.compress(Bitmap.CompressFormat.JPEG,96,out)) throw new IOException("Test camera write");
        }
        page.recycle();
    }
    private void screenshot(String name) {
        waitForIdleSync();
        Bitmap[] b={null};
        runOnMainSync(()->{
            View v=activity.root;
            b[0]=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);
            v.draw(new Canvas(b[0]));
        });
        try(FileOutputStream out=activity.openFileOutput(name+".png",0)) {
            b[0].compress(Bitmap.CompressFormat.PNG,100,out); b[0].recycle();
        } catch(IOException e) { throw new RuntimeException(e); }
    }
    private void swipePreview(int page,boolean next) {
        runOnMainSync(()->{
            View view=find(activity.root,"Zoom page "+page);
            expect(view!=null,"Missing page preview");
            long time=SystemClock.uptimeMillis();
            for(int i=0;i<3;i++) {
                int type=i==0?MotionEvent.ACTION_DOWN:i==1?MotionEvent.ACTION_MOVE:MotionEvent.ACTION_UP;
                float x=view.getWidth()*(.5f+(next?1-i:i-1)*.28f);
                MotionEvent e=MotionEvent.obtain(time,time+i*80,type,x,view.getHeight()*.5f,0);
                view.dispatchTouchEvent(e); e.recycle();
            }
        });
        waitForIdleSync();
        expect(prefs.getInt("index",-1)==(next?page:page-2),"Swipe changed to wrong page");
    }
    private void exercise() throws Exception {
        Context c=getTargetContext();
        prefs=c.getSharedPreferences("scanner",Context.MODE_PRIVATE);
        expect(size()==0 && History.read(prefs).isEmpty(),"Use a clean test emulator");
        addMonitor(new ActivityMonitor() {
            @Override public ActivityResult onStartActivity(Intent i) {
                if(!MediaStore.ACTION_IMAGE_CAPTURE.equals(i.getAction())) return null;
                if(cancel) return new ActivityResult(Activity.RESULT_CANCELED,null);
                Uri output=i.getParcelableExtra(MediaStore.EXTRA_OUTPUT);
                try { photograph(output,++picture==1 ? 3 : 1); }
                catch(Exception e) { cameraError=e.toString(); }
                return new ActivityResult(Activity.RESULT_OK,null);
            }
        });
        activity=(MainActivity)startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        if(activity.dark) tap("Use light theme");
        screenshot("home");
        tap("Use dark theme"); screenshot("night");
        expect(activity.dark && prefs.getBoolean("dark",false),"Dark theme did not persist");
        tap("Use light theme");
        tap("Read the privacy policy"); positive();
        trace("Checked appearance toggle and offline privacy policy");
        tap("Scan now");
        until(()->size()==1,"camera");
        String first=draft();
        cancel=true; tap("Retake"); waitForIdleSync();
        expect(first.equals(draft()),"Cancelled retake changed the page");
        cancel=false; tap("Retake");
        until(()->!draft().equals(first),"replacement");
        expect(size()==1,"Retake appended an extra page");
        trace("Retake keeps position and cancellation preserves the draft");
        Uri one=CaptureProvider.uri(UUID.randomUUID()+".jpg"),two=CaptureProvider.uri(UUID.randomUUID()+".jpg");
        for(Uri u:new Uri[]{one,two}) CaptureProvider.file(c,u.getLastPathSegment()).createNewFile();
        photograph(one,2); photograph(two,3);
        ClipData batch=ClipData.newRawUri("First",one); batch.addItem(new ClipData.Item(two));
        Intent selected=new Intent(); selected.setClipData(batch);
        runOnMainSync(()->activity.onActivityResult(42,Activity.RESULT_OK,selected));
        until(()->size()==3,"multi-select");
        tap("Page 3"); tap("Delete"); positive();
        until(()->size()==2,"delete");
        tap("Page 1"); swipePreview(1,true); swipePreview(2,false);
        tap("Back"); tap("Continue scanning");
        tap("Rotate"); tap("B&W");
        waitForIdleSync();
        expect(new JSONArray(draft()).getJSONObject(0).getBoolean("ink"),"Filter was not persisted");
        tap("Color"); tap("Rotate"); tap("Rotate"); tap("Rotate");
        tap("Crop");
        until(()->{
            boolean[] exists={false};
            runOnMainSync(()->exists[0]=find(activity.root,"Find edges")!=null);
            return exists[0];
        },"crop");
        tap("Find edges"); tap("Apply");
        expect(new JSONArray(draft()).getJSONObject(0).getJSONArray("points").getDouble(0)>0,"Edge estimate");
        trace("Imported, selected, deleted, rotated, filtered and cropped");
        tap("Page 2"); tap("Crop");
        until(()->{
            boolean[] exists={false}; runOnMainSync(()->exists[0]=find(activity.root,"Apply")!=null);
            return exists[0];
        },"crop second");
        tap("Find edges"); tap("Apply");
        SystemClock.sleep(3000); screenshot("review");
        tap("Save PDF"); positive();
        until(()->size()==0 && !History.read(prefs).isEmpty(),"PDF save");
        History h=History.read(prefs).get(0);
        try(ParcelFileDescriptor pdf=c.getContentResolver().openFileDescriptor(h.uri,"r");
            PdfRenderer renderer=new PdfRenderer(pdf)) {
            expect(renderer.getPageCount()==2,"PDF page count");
            for(int i=0;i<2;i++) try(PdfRenderer.Page page=renderer.openPage(i)) {
                Bitmap rendered=Bitmap.createBitmap(320,480,Bitmap.Config.ARGB_8888);
                page.render(rendered,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                expect(page.getHeight()>page.getWidth(),"Paper orientation");
                rendered.recycle();
            }
        }
        trace("Opened two rendered pages in "+h.name);
        runOnMainSync(()->{
            for(View v:WindowInspector.getGlobalWindowViews()) {
                Button dismiss=v.findViewById(android.R.id.button2);
                if(dismiss!=null && dismiss.isShown()) dismiss.performClick();
            }
        });
        waitForIdleSync(); screenshot("recent");
        tap("Search PDFs");
        runOnMainSync(()->{
            EditText query=activity.root.findViewWithTag("pdf-query");
            query.setText("unmatched name");
            expect(find(activity.root,h.name)==null,"Unmatched result stayed visible");
            query.setText(h.name.toUpperCase(Locale.ROOT));
            expect(find(activity.root,h.name)!=null,"Case-insensitive lookup failed");
        });
        tap("Back");
        trace("Checked PDF name search");
    }
    @Override public void onStart() {
        Bundle outcome=new Bundle();
        try {
            exercise();
            outcome.putString("stream","\nAll scanner checks passed.\n");
            finish(Activity.RESULT_OK,outcome);
        } catch(Throwable e) {
            outcome.putString("stream",android.util.Log.getStackTraceString(e));
            finish(Activity.RESULT_CANCELED,outcome);
        }
    }
}
