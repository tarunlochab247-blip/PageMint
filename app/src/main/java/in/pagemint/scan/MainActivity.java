package in.pagemint.scan;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.text.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

public final class MainActivity extends Screen {
    private static final int CAMERA=41, PICK=42, CREATE=43;
    private static final int HOME=0, REVIEW=1, CROP=2, ZOOM=3, SEARCH=4;
    private static final int GRANTS=Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    private final ArrayList<Page> pages=new ArrayList<>();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private SharedPreferences state;
    private List<History> recent;
    private int current,screen,replace=-1;
    private Runnable unregisterBack;
    private volatile int generation;
    private String pending, exportName;
    private View blocker;
    private final Map<Page,Bitmap> thumbs=new LinkedHashMap<Page,Bitmap>(32,.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Page,Bitmap> entry) { return size()>36; }
    };

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        state=getSharedPreferences("scanner",MODE_PRIVATE);
        recent=History.read(state);
        boolean systemNight=(getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        palette(state.getBoolean("dark",systemNight));
        setUp();
        try {
            JSONArray a=new JSONArray(state.getString("draft","[]"));
            for(int i=0;i<a.length();i++) {
                Page p=Page.read(Scans.folder(this),a.getJSONObject(i));
                if(p.file.isFile()) pages.add(p);
            }
        } catch(JSONException ignored) { toast("Some pages could not be restored."); }
        current=Math.min(state.getInt("index",0),Math.max(0,pages.size()-1));
        if(saved!=null) {
            pending=saved.getString("capture");
            replace=saved.getInt("replace",-1);
            exportName=saved.getString("export");
        }
        if(!pages.isEmpty() && (saved==null || saved.getInt("screen")!=HOME)) review();
        else home();
        cleanUnused();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("capture",pending);
        out.putInt("replace",replace);
        out.putString("export",exportName);
        out.putInt("screen",screen);
    }
    @Override protected void onDestroy() {
        if(unregisterBack!=null) unregisterBack.run();
        generation++; worker.shutdown(); super.onDestroy();
    }
    // At home let Android perform the system Back gesture. Intercept only inside a flow.
    private void syncBackNavigation() {
        if(Build.VERSION.SDK_INT<33) return;
        boolean intercept=screen!=HOME || blocker!=null;
        if(intercept && unregisterBack==null) {
            android.window.OnBackInvokedCallback cb=this::navigateBack;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,cb);
            unregisterBack=()->getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(cb);
        } else if(!intercept && unregisterBack!=null) {
            unregisterBack.run(); unregisterBack=null;
        }
    }
    @Override public void onBackPressed() { navigateBack(); }
    private void navigateBack() {
        if(blocker!=null) return;
        if(screen==HOME) super.onBackPressed();
        else if(screen==REVIEW || screen==SEARCH) home();
        else review();
    }
    private void cleanUnused() {
        Set<File> keep=new HashSet<>();
        for(Page p:pages) keep.add(p.file);
        File[] drafts=Scans.folder(this).listFiles();
        if(drafts!=null) for(File file:drafts)
            if(file.getName().endsWith(".jpg")&&!keep.contains(file)) file.delete();
        File[] cached=getCacheDir().listFiles();
        if(cached!=null) for(File f:cached)
            if(f.getName().endsWith(".jpg")&&!f.getName().equals(pending)) f.delete();
    }
    private void persist() {
        JSONArray a=new JSONArray();
        try { for(Page p:pages) a.put(p.json()); }
        catch(JSONException e) { throw new IllegalStateException(e); }
        state.edit().putString("draft",a.toString()).putInt("index",current)
            .putString("recent",History.encode(recent)).apply();
    }
    private void go(int next,int side) {
        if(screen==SEARCH) getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(root.getWindowToken(),0);
        screen=next; generation++; clear(side); syncBackNavigation();
    }
    private String count(int n) { return n+(n==1?" page":" pages"); }
    private String stamp(long millis,String format) {
        return new SimpleDateFormat(format,Locale.ENGLISH).format(new Date(millis));
    }
    private void privacyPolicy() {
        StringBuilder body=new StringBuilder();
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                getResources().openRawResource(R.raw.privacy),java.nio.charset.StandardCharsets.UTF_8))) {
            reader.readLine();
            String line;
            while((line=reader.readLine())!=null) body.append(line).append('\n');
        } catch(IOException e) {
            toast("Couldn’t read the privacy policy. Please reopen PageMint.");
            return;
        }
        info("PageMint privacy policy",body.toString().trim());
    }
    private void home() {
        go(HOME,20);
        LinearLayout top=row();
        top.addView(icon(R.drawable.ic_launcher,0),lp(dp(38),dp(38)));
        gap(top,7);
        TextView brand=title("PageMint",25,TEXT,LEFT);
        brand.setSingleLine();
        brand.setAutoSizeTextTypeUniformWithConfiguration(18,25,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        top.addView(brand,grow());
        top.addView(iconButton(dark?R.drawable.ic_sun:R.drawable.ic_moon,dark?"Use light theme":"Use dark theme",()->{
            state.edit().putBoolean("dark",!dark).apply();
            palette(!dark); systemBars(); home();
        }),lp(dp(48),dp(48)));
        gap(top,8);
        top.addView(iconButton(R.drawable.ic_info,"How PageMint works",()->info("How PageMint works",
            "Scan a page with your camera or import photos. Swipe the preview or tap a thumbnail to change pages. Crop straightens the four corners and B&W increases contrast.\n\nYour draft stays on this device until you save or discard it. "
            +(Build.VERSION.SDK_INT>=29?"PDFs go to Downloads → PageMint.":"Choose a local folder when saving a PDF.")
            +" PageMint works offline.")),lp(dp(48),dp(48)));
        root.addView(top,lp(FULL,dp(80)));
        ScrollView scroll=new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        LinearLayout list=col(); list.setGravity(Gravity.TOP);
        scroll.addView(list); gap(list,6);
        scanCard(list);
        gap(list,12);
        boolean draft=!pages.isEmpty();
        LinearLayout item=row(); pad(item,15,0);
        item.setBackground(round(SURFACE,21,BORDER));
        ImageView photo=icon(R.drawable.ic_photo,dark?0xffc2b5ff:0xff6755b9);
        pad(photo,11,11); photo.setBackground(round(dark?0xff393254:0xffefecff,15,0));
        item.addView(photo,lp(dp(46),dp(46))); gap(item,13);
        LinearLayout detail=col();
        detail.addView(single("Import photos",17,TEXT,true),lp(FULL,AUTO)); gap(detail,4);
        detail.addView(single(draft?"Add photos to your draft":"Choose one or more images",13,SUB,false),lp(FULL,AUTO));
        item.addView(detail,grow()); item.addView(icon(R.drawable.ic_next,SUB),lp(dp(20),dp(20)));
        list.addView(action(item,"Import photos",()->pick(-1)),lp(FULL,dp(78)));
        gap(list,22);
        LinearLayout section=row();
        section.addView(title("Recent PDFs",21,TEXT,LEFT),grow());
        if(!recent.isEmpty()) {
            section.addView(iconButton(R.drawable.ic_search,"Search PDFs",this::search),lp(dp(48),dp(48)));
        }
        list.addView(section,lp(FULL,dp(recent.isEmpty()?36:50)));
        if(recent.isEmpty()) {
            LinearLayout empty=col();
            gap(empty,12);
            empty.addView(new PaperArt(this,true),lp(dp(144),dp(92))); gap(empty,12);
            empty.addView(label("No PDFs yet",17,TEXT,true),lp(FULL,AUTO)); gap(empty,6);
            empty.addView(label("Your saved scans will appear here.",14,SUB,false),lp(FULL,AUTO));
            gap(empty,18);
            list.addView(empty,new LinearLayout.LayoutParams(FULL,AUTO,1f));
        } else {
            gap(list,9);
            for(History h:recent) addHistory(list,h);
        }
        root.addView(scroll,fill());
        LinearLayout privacy=row();
        privacy.addView(icon(R.drawable.ic_lock,SUB),lp(dp(15),dp(15))); gap(privacy,6);
        privacy.addView(label("On this device  ·  ",13,SUB,false),lp(AUTO,AUTO));
        privacy.addView(label("Privacy policy",13,GREEN,true),lp(AUTO,AUTO));
        root.addView(action(privacy,"Read the privacy policy",this::privacyPolicy),lp(FULL,dp(50)));
    }
    private void scanCard(LinearLayout list) {
        boolean draft=!pages.isEmpty();
        LinearLayout card=row();
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xff103a37,0xff075348,0xff08765e});
        bg.setCornerRadius(dp(26)); card.setBackground(bg);
        int inset=getResources().getConfiguration().screenWidthDp<355?15:22;
        card.setPadding(dp(inset),dp(24),dp(8),dp(24));
        LinearLayout left=col(); left.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        TextView headline=title(draft?"Your draft":"Scan to PDF",27,WHITE,LEFT);
        headline.setSingleLine();
        headline.setAutoSizeTextTypeUniformWithConfiguration(18,27,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        left.addView(headline,lp(FULL,dp(36)));
        gap(left,5);
        TextView sub=label(draft?count(pages.size())+" · In progress":"Turn paper into a\nPDF with your camera.",14,0xffd0eee5,false);
        sub.setLineSpacing(dp(3),1); sub.setGravity(LEFT);
        left.addView(sub,lp(FULL,AUTO)); gap(left,22);
        LinearLayout scan=row(); scan.setBackground(round(MINT,26,0)); pad(scan,10,0);
        scan.addView(icon(draft?R.drawable.ic_next:R.drawable.ic_camera,PINE),lp(dp(21),dp(21)));
        gap(scan,7);
        TextView text=label(draft?"Continue":"Scan now",16,PINE,true);
        text.setSingleLine(); text.setAutoSizeTextTypeUniformWithConfiguration(12,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        scan.addView(text,lp(AUTO,dp(30)));
        left.addView(scan,lp(dp(140),dp(49)));
        card.addView(left,new LinearLayout.LayoutParams(0,AUTO,.53f));
        View art;
        if(draft) {
            ImageView mini=new ImageView(this);
            mini.setScaleType(ImageView.ScaleType.FIT_CENTER);
            mini.setRotation(5f); pad(mini,10,8);
            load(mini,pages.get(current),320); art=mini;
        } else art=new PaperArt(this,false);
        card.addView(art,new LinearLayout.LayoutParams(0,dp(160),.47f));
        list.addView(action(card,draft?"Continue scanning":"Scan now",()->{
            if(draft) review(); else capture(-1);
        }),lp(FULL,AUTO));
        if(draft) {
            gap(list,12);
            list.addView(button("Add to draft",R.drawable.ic_camera,true,()->capture(-1)),lp(FULL,dp(54)));
        }
    }
    private void addHistory(LinearLayout list,History h) {
        LinearLayout item=row(); pad(item,14,0);
        item.setBackground(round(SURFACE,19,BORDER));
        ImageView file=icon(R.drawable.ic_file,GREEN); pad(file,10,10);
        file.setBackground(round(PALE,13,0)); item.addView(file,lp(dp(44),dp(44)));
        gap(item,12);
        LinearLayout detail=col();
        detail.addView(single(h.name,16,TEXT,true),lp(FULL,AUTO));
        gap(detail,5);
        detail.addView(single(count(h.count)+"   ·   "+stamp(h.time,"d MMM, h:mm a"),13,SUB,false),lp(FULL,AUTO));
        item.addView(detail,grow()); item.addView(icon(R.drawable.ic_dots,SUB),lp(dp(22),dp(22)));
        list.addView(action(item,h.name,()->savedOptions(h,false)),lp(FULL,dp(76)));
        gap(list,10);
    }
    private void search() {
        go(SEARCH,20);
        LinearLayout bar=row();
        bar.addView(iconButton(R.drawable.ic_back,"Back",this::home),lp(dp(48),dp(48))); gap(bar,10);
        EditText field=new EditText(this); field.setSingleLine();
        field.setTag("pdf-query"); field.setHint("Search recent PDFs"); field.setTextSize(16);
        field.setBackground(round(SURFACE,26,BORDER)); pad(field,16,0);
        field.setTextColor(TEXT); field.setHintTextColor(SUB);
        bar.addView(field,new LinearLayout.LayoutParams(0,dp(50),1f));
        root.addView(bar,lp(FULL,dp(82)));
        ScrollView scroll=new ScrollView(this);
        LinearLayout results=col(); scroll.addView(results); root.addView(scroll,fill());
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int length,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(Editable s) {
                String query=s.toString().trim().toLowerCase(Locale.ROOT);
                results.removeAllViews();
                for(History h:recent) if(h.name.toLowerCase(Locale.ROOT).contains(query)) addHistory(results,h);
                if(results.getChildCount()==0) results.addView(label("No matching PDFs",16,SUB,false),lp(FULL,dp(90)));
                scroll.scrollTo(0,0);
            }
        });
        field.setText("");
        field.setFocusableInTouchMode(true);
        field.post(()->{
            if(screen!=SEARCH || !field.isAttachedToWindow()) return;
            field.requestFocus();
            getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .showSoftInput(field,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        });
    }
    private void load(ImageView view,Page p,int max) {
        boolean thumb=max<=160;
        if(thumb && thumbs.containsKey(p)) { view.setImageBitmap(thumbs.get(p)); return; }
        int token=generation;
        worker.execute(()->{
            if(token!=generation) return;
            try {
                Bitmap image=Scans.render(this,p,max);
                runOnUiThread(()->{
                    if(token==generation) {
                        view.setImageBitmap(image);
                        if(thumb) thumbs.put(p,image);
                    } else image.recycle();
                });
            } catch(IOException|RuntimeException|OutOfMemoryError e) {
                runOnUiThread(()->{ if(token==generation && !thumb) toast("This photo could not be opened. Try retaking it."); });
            }
        });
    }
    private void review() {
        if(pages.isEmpty()) { home(); return; }
        go(REVIEW,16);
        Page p=pages.get(current);
        header("Review pages",this::home,R.drawable.ic_dots,"Page options",this::options);
        FrameLayout preview=new FrameLayout(this) {
            float startX,startY;
            @Override public boolean onTouchEvent(MotionEvent e) {
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN) { startX=e.getX(); startY=e.getY(); }
                if(e.getActionMasked()==MotionEvent.ACTION_UP) {
                    float distance=e.getX()-startX;
                    if(Math.abs(distance)>dp(46) && Math.abs(distance)>1.5f*Math.abs(e.getY()-startY)) {
                        setPressed(false);
                        selectPage(current+(distance<0?1:-1)); return true;
                    }
                }
                return super.onTouchEvent(e);
            }
            @Override public boolean performClick() { return super.performClick(); }
        };
        gap(root,5);
        preview.setBackground(round(BOARD,24,0));
        preview.setClipToOutline(true);
        ImageView photo=new ImageView(this); pad(photo,18,18); photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.addView(photo,box(FULL,FULL,CENTER)); load(photo,p,1350);
        TextView position=label((current+1)+"  /  "+pages.size(),13,WHITE,true);
        position.setBackground(round(0xdd142e2c,20,0)); pad(position,12,7);
        FrameLayout.LayoutParams pos=box(AUTO,AUTO,Gravity.BOTTOM|Gravity.START);
        pos.setMargins(dp(10),0,0,dp(10)); preview.addView(position,pos);
        ImageView expand=icon(R.drawable.ic_expand,WHITE); pad(expand,9,9);
        expand.setBackground(round(0xdd142e2c,20,0));
        FrameLayout.LayoutParams exp=box(dp(36),dp(36),Gravity.BOTTOM|Gravity.END);
        exp.setMargins(0,0,dp(10),dp(10)); preview.addView(expand,exp);
        root.addView(action(preview,"Zoom page "+(current+1),this::zoom),fill());
        gap(root,12);
        HorizontalScrollView scroller=new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false); scroller.setFillViewport(true);
        LinearLayout strip=row(); scroller.addView(strip);
        for(int i=0;i<pages.size();i++) {
            int index=i;
            if(i>0) gap(strip,8);
            FrameLayout tile=new FrameLayout(this);
            android.graphics.drawable.GradientDrawable edge=round(i==current?PALE:SURFACE,12,BORDER);
            if(i==current) edge.setStroke(dp(2.5f),GREEN);
            tile.setBackground(edge);
            ImageView img=new ImageView(this); pad(img,5,5); img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            tile.addView(img,box(FULL,FULL,CENTER)); load(img,pages.get(i),150);
            TextView num=label(""+(i+1),11,i==current?ON_PRIMARY:WHITE,true);
            num.setBackground(round(i==current?PRIMARY:0xd52f4741,6,0)); pad(num,4,2);
            FrameLayout.LayoutParams idx=box(AUTO,AUTO,Gravity.BOTTOM|Gravity.START);
            idx.setMargins(dp(3),0,0,dp(3)); tile.addView(num,idx);
            action(tile,"Page "+(i+1),()->selectPage(index));
            tile.setSelected(i==current);
            strip.addView(tile,lp(dp(54),dp(70)));
            if(i==current) scroller.post(()->scroller.scrollTo(tile.getLeft()-scroller.getWidth()/2+tile.getWidth()/2,0));
        }
        gap(strip,8);
        ImageView add=icon(R.drawable.ic_add,GREEN); add.setBackground(round(PALE,11,0)); pad(add,14,16);
        strip.addView(action(add,"Add another page",()->choose(-1)),lp(dp(54),dp(70)));
        root.addView(scroller,lp(FULL,dp(72)));
        gap(root,12);
        LinearLayout toolbar=row();
        toolbar.setBackground(round(SURFACE,22,BORDER)); pad(toolbar,3,3);
        toolbar.addView(tool("Retake",R.drawable.ic_camera,TEXT,()->capture(current)),grow());
        toolbar.addView(tool("Crop",R.drawable.ic_crop,TEXT,this::crop),grow());
        toolbar.addView(tool("Rotate",R.drawable.ic_rotate,TEXT,()->edit(p.rotate())),grow());
        LinearLayout ink=tool(p.ink?"Color":"B&W",R.drawable.ic_ink,p.ink?GREEN:TEXT,()->edit(p.filter()));
        if(p.ink) ink.setBackground(round(PALE,17,0));
        toolbar.addView(ink,grow());
        toolbar.addView(tool("Delete",R.drawable.ic_trash,RED,this::delete),grow());
        root.addView(toolbar,lp(FULL,dp(72))); gap(root,14);
        LinearLayout controls=row();
        controls.addView(button("Add page",R.drawable.ic_add,false,()->choose(-1)),grow()); gap(controls,10);
        controls.addView(button("Save PDF",R.drawable.ic_save,true,this::namePdf),grow());
        root.addView(controls,lp(FULL,dp(54))); gap(root,16);
    }
    private void selectPage(int index) {
        if(index<0 || index>=pages.size() || index==current) return;
        current=index; persist(); review();
    }
    private void zoom() {
        go(ZOOM,16);
        header("Page "+(current+1),this::review,R.drawable.ic_close,"Close",this::review);
        ZoomView big=new ZoomView(this);
        root.addView(big,fill()); load(big,pages.get(current),2200);
        root.addView(label("Pinch or double-tap to zoom",14,SUB,false),lp(FULL,dp(52)));
    }
    private void edit(Page p) {
        thumbs.remove(pages.set(current,p)); persist(); review();
    }
    private void crop() {
        Page p=pages.get(current);
        task("Opening photo…",()->Scans.source(this,p,1500),b->{
            go(CROP,16);
            CropView editor=new CropView(this,b,p.corners);
            header("Adjust corners",this::review,R.drawable.ic_undo,"Reset crop",()->{
                editor.corners=Page.full(); editor.invalidate();
            });
            root.addView(label("Drag the handles to the edges of the paper.",14,SUB,false),lp(FULL,dp(44)));
            editor.setBackground(round(BOARD,22,0));
            root.addView(editor,fill());
            gap(root,12);
            LinearLayout controls=row();
            controls.addView(button("Find edges",R.drawable.ic_scan,false,()->{
                if(!editor.detect()) toast("Couldn’t find clear edges. Drag the four handles instead.");
            }),grow());
            gap(controls,10);
            controls.addView(button("Apply",R.drawable.ic_check,true,()->edit(p.crop(editor.corners))),grow());
            root.addView(controls,lp(FULL,dp(54))); gap(root,16);
        });
    }
    private void options() {
        String[] choices={"Replace from photos","Move earlier","Move later","Reset edits","Discard draft"};
        present(dialog().setTitle("Page "+(current+1)).setItems(choices,(dialog,i)->{
            if(i==0) pick(current);
            if(i==1 || i==2) {
                int to=current+(i==1?-1:1);
                if(to<0 || to>=pages.size()) { toast(i==1?"Already first":"Already last"); return; }
                Collections.swap(pages,current,to); current=to; persist(); review();
            }
            if(i==3) edit(new Page(pages.get(current).file));
            if(i==4) confirm("Discard this draft?","All "+count(pages.size())+" will be removed. Saved PDFs stay on your device.","Discard",()->{
                pages.clear(); current=0; thumbs.clear(); persist(); cleanUnused(); home();
            });
        }));
    }
    private void delete() {
        confirm("Delete page "+(current+1)+"?","This removes the page from your draft. Original gallery photos are kept.","Delete",()->{
            Page old=pages.remove(current); thumbs.remove(old);
            current=Math.max(0,Math.min(current,pages.size()-1));
            persist(); old.file.delete(); review();
        });
    }
    private void choose(int target) {
        present(dialog().setTitle("Add pages")
            .setItems(new String[]{"Use camera","Import photos"},(d,i)->{ if(i==0) capture(target); else pick(target); }));
    }
    private void capture(int target) {
        replace=target;
        pending=UUID.randomUUID()+".jpg";
        try {
            if(!CaptureProvider.file(this,pending).createNewFile()) throw new IOException();
            Uri output=CaptureProvider.uri(pending);
            Intent camera=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            camera.putExtra(MediaStore.EXTRA_OUTPUT,output);
            camera.setClipData(ClipData.newRawUri("Page",output));
            camera.addFlags(GRANTS);
            startActivityForResult(camera,CAMERA);
        } catch(IOException|RuntimeException e) {
            clearCamera(pending); pending=null;
            present(dialog().setTitle("Camera unavailable")
                .setMessage("You can choose an existing picture instead.")
                .setPositiveButton("Import",(d,i)->pick(target)).setNegativeButton("Cancel",null));
        }
    }
    private void clearCamera(String name) {
        if(name==null) return;
        revokeUriPermission(CaptureProvider.uri(name),GRANTS);
        CaptureProvider.file(this,name).delete();
    }
    private void pick(int target) {
        replace=target;
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,target<0);
        try { startActivityForResult(intent,PICK); }
        catch(ActivityNotFoundException e) { toast("No photo picker is installed."); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==CREATE) {
            if(result==RESULT_OK && data!=null && data.getData()!=null && exportName!=null) {
                Uri u=data.getData();
                try { getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION); }
                catch(RuntimeException ignored) { }
                save(u);
            }
            return;
        }
        if(request!=CAMERA && request!=PICK) return;
        String cameraFile=request==CAMERA?pending:null;
        final int target=replace;
        pending=null; replace=-1;
        if(result!=RESULT_OK) { clearCamera(cameraFile); return; }
        List<Uri> input=new ArrayList<>();
        if(cameraFile!=null && CaptureProvider.file(this,cameraFile).length()>0) {
            input.add(Uri.fromFile(CaptureProvider.file(this,cameraFile)));
        } else if(data!=null) {
            if(data.getClipData()!=null) {
                ClipData clip=data.getClipData();
                for(int i=0;i<clip.getItemCount();i++) input.add(clip.getItemAt(i).getUri());
            } else if(data.getData()!=null) input.add(data.getData());
            input.removeIf(u->u==null||!"content".equals(u.getScheme()));
        }
        if(input.isEmpty()) {
            clearCamera(cameraFile); toast("No photo was received. Try again or import a photo."); return;
        }
        task(input.size()==1?"Preparing page…":"Adding "+count(input.size())+"…",()->{
            ArrayList<Page> added=new ArrayList<>();
            try {
                for(Uri u:input) {
                    try { added.add(Scans.ingest(this,u)); }
                    catch(IOException|RuntimeException ignored) { }
                    if(target>=0) break;
                }
            } finally { clearCamera(cameraFile); }
            return added;
        },added->{
            if(added.isEmpty()) { toast("Couldn’t open this photo. Try a JPEG or PNG."); return; }
            File old=null;
            if(target>=0 && target<pages.size()) {
                current=target;
                Page original=pages.set(target,added.get(0)); old=original.file; thumbs.remove(original);
            } else {
                current=pages.size(); pages.addAll(added);
            }
            persist(); if(old!=null) old.delete(); review();
            if(target<0 && added.size()<input.size()) toast("Added "+added.size()+" of "+input.size()+" photos. The others couldn’t be opened.");
        });
    }
    private <T> void task(String message,Callable<T> job,Consumer<T> done) {
        if(blocker!=null) return;
        LinearLayout cover=col();
        cover.setClickable(true); cover.setFocusable(true); cover.setBackgroundColor((BG&0x00ffffff)|0xf2000000);
        cover.addView(new ProgressBar(this),lp(dp(42),dp(42))); gap(cover,14);
        cover.addView(label(message,16,TEXT,true),lp(FULL,AUTO));
        blocker=cover; syncBackNavigation(); frame.addView(cover,box(FULL,FULL,CENTER));
        worker.execute(()->{
            try {
                T result=job.call();
                runOnUiThread(()->{
                    if(isDestroyed()) return;
                    frame.removeView(cover); blocker=null; syncBackNavigation(); done.accept(result);
                });
            } catch(Exception|OutOfMemoryError e) {
                runOnUiThread(()->{
                    if(isDestroyed()) return;
                    frame.removeView(cover); blocker=null; syncBackNavigation();
                    info("Couldn’t finish","Your existing pages are unchanged. Check the available storage and try again.");
                });
            }
        });
    }
    private void namePdf() {
        LinearLayout body=col(); pad(body,22,6);
        EditText input=new EditText(this);
        input.setSingleLine(); input.setSelectAllOnFocus(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        input.setText(getString(R.string.scan_name,stamp(System.currentTimeMillis(),"yyyy-MM-dd HH.mm.ss")));
        input.setTextSize(16); input.setTextColor(TEXT); input.setHintTextColor(SUB);
        input.setBackground(round(BG,14,BORDER)); pad(input,12,0);
        input.setHint("Document name");
        body.addView(input,lp(FULL,dp(54))); gap(body,6);
        TextView meta=label(count(pages.size())+"  ·  "+(Build.VERSION.SDK_INT>=29?"Downloads / PageMint":"Choose a folder next"),14,SUB,false);
        meta.setGravity(LEFT); body.addView(meta,lp(FULL,AUTO));
        AlertDialog dlg=present(dialog().setTitle("Save PDF").setView(body)
            .setPositiveButton("Save",null).setNegativeButton("Cancel",null));
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String base=input.getText().toString().trim().replaceFirst("(?i)\\.pdf$","").trim();
            if(base.isEmpty() || base.startsWith(".") || base.matches(".*[\\\\/:*?\"<>|\\p{Cntrl}].*")) {
                input.setError("Use a name without special file characters"); return;
            }
            exportName=base+".pdf"; dlg.dismiss();
            if(Build.VERSION.SDK_INT>=29) save(null);
            else {
                Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/pdf").putExtra(Intent.EXTRA_TITLE,exportName)
                    .putExtra(Intent.EXTRA_LOCAL_ONLY,true);
                try { startActivityForResult(intent,CREATE); }
                catch(ActivityNotFoundException e) { toast("A file manager is required to save a PDF."); }
            }
        });
    }
    private void save(Uri destination) {
        List<Page> batch=new ArrayList<>(pages);
        task("Saving "+count(batch.size())+" as PDF…",()->{
            Uri result=Scans.save(this,batch,exportName,destination);
            return new History(result,Scans.displayName(this,result,exportName),batch.size(),System.currentTimeMillis());
        },h->{
            recent.add(0,h); if(recent.size()>40) recent.remove(recent.size()-1);
            pages.clear(); current=0; thumbs.clear(); persist(); cleanUnused(); home();
            savedOptions(h,true);
        });
    }
    private void savedOptions(History h,boolean fresh) {
        String location=Build.VERSION.SDK_INT>=29?"Downloads / PageMint":"Your chosen folder";
        LinearLayout content=col(); pad(content,22,12);
        if(fresh) {
            TextView name=label(h.name,16,TEXT,true); name.setGravity(LEFT);
            content.addView(name,lp(FULL,AUTO)); gap(content,8);
        }
        TextView meta=label(count(h.count)+"  ·  "+location,14,SUB,false);
        meta.setGravity(LEFT); content.addView(meta,lp(FULL,AUTO)); gap(content,18);
        AlertDialog dlg=dialog().setTitle(fresh?"PDF saved":h.name)
                .setView(content).setNegativeButton(fresh?"Done":"Close",null).create();
        LinearLayout actions=row();
        actions.addView(button("Open",R.drawable.ic_file,true,()->{ dlg.dismiss(); launch(h,false); }),grow());
        gap(actions,10);
        actions.addView(button("Share",R.drawable.ic_share,false,()->{ dlg.dismiss(); launch(h,true); }),grow());
        content.addView(actions,lp(FULL,dp(50)));
        if(!fresh) dlg.setButton(AlertDialog.BUTTON_NEUTRAL,"Remove from list",(d,i)->{ recent.remove(h); persist(); home(); });
        present(dlg);
    }
    private void launch(History h,boolean share) {
        try(android.os.ParcelFileDescriptor p=getContentResolver().openFileDescriptor(h.uri,"r")) {
            if(p==null) throw new FileNotFoundException();
        } catch(IOException|RuntimeException e) {
            toast("This PDF has moved or was deleted. Check your Files app."); return;
        }
        Intent i=new Intent(share?Intent.ACTION_SEND:Intent.ACTION_VIEW);
        if(share) {
            i.setType("application/pdf"); i.putExtra(Intent.EXTRA_STREAM,h.uri);
            i.setClipData(ClipData.newRawUri("PDF",h.uri));
        } else i.setDataAndType(h.uri,"application/pdf");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivity(share?Intent.createChooser(i,"Share PDF"):i); }
        catch(ActivityNotFoundException|SecurityException e) {
            toast(share?"No sharing apps available.":"No PDF viewer installed. The PDF is saved in Files.");
        }
    }
}
