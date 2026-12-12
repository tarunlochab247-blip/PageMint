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
    private static final int HOME=0, REVIEW=1, CROP=2, ZOOM=3;
    private static final int GRANTS=Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    private final ArrayList<Page> pages=new ArrayList<>();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private SharedPreferences state;
    private List<History> recent;
    private int current,screen,replace=-1;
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
        generation++; worker.shutdown(); super.onDestroy();
    }
    @Override public void onBackPressed() {
        if(blocker!=null) return;
        if(screen==HOME) super.onBackPressed();
        else if(screen==REVIEW) home();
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
        screen=next; generation++; clear(side);
    }
    private String count(int n) { return n+(n==1?" page":" pages"); }
    private String stamp(long millis,String format) {
        return new SimpleDateFormat(format,Locale.ENGLISH).format(new Date(millis));
    }
    private void home() {
        go(HOME,20);
        LinearLayout top=row();
        top.addView(icon(R.drawable.ic_launcher,0),lp(dp(36),dp(36)));
        gap(top,9);
        TextView brand=single("PageMint",23,TEXT,true);
        brand.setLetterSpacing(-.035f);
        top.addView(brand,grow());
        top.addView(iconButton(R.drawable.ic_info,"How PageMint works",()->info("How PageMint works",
            "Scan a page with your camera or import photos. Tap a thumbnail to review that page. Crop straightens the four corners, and B&W makes text easier to read.\n\nYour unfinished scan stays on this device until you save or discard it. "
            +(Build.VERSION.SDK_INT>=29?"PDFs go to Downloads → PageMint.":"Choose a local folder when saving a PDF.")
            +" PageMint works offline.")),lp(dp(48),dp(48)));
        root.addView(top,lp(FULL,dp(72)));
        boolean empty=recent.isEmpty()&&pages.isEmpty();
        if(empty) {
            LinearLayout intro=col();
            intro.addView(new Space(this),new LinearLayout.LayoutParams(1,0,.28f));
            intro.addView(new PaperArt(this),new LinearLayout.LayoutParams(FULL,0,1.55f));
            gap(intro,14);
            TextView title=label("Scan your first page",27,TEXT,true);
            title.setLetterSpacing(-.035f);
            intro.addView(title,lp(FULL,AUTO)); gap(intro,10);
            TextView sub=label("Take a photo or import pictures.\nReview each page and save one PDF.",15,SUB,false);
            sub.setLineSpacing(dp(4),1); intro.addView(sub,lp(FULL,AUTO));
            intro.addView(new Space(this),new LinearLayout.LayoutParams(1,0,.60f));
            root.addView(intro,fill());
        } else {
            ScrollView scroll=new ScrollView(this);
            LinearLayout list=col();
            list.setGravity(Gravity.TOP);
            scroll.addView(list);
            if(!pages.isEmpty()) {
                gap(list,14);
                LinearLayout draft=row(); pad(draft,14,14);
                draft.setBackground(round(PALE,18,0));
                ImageView mini=new ImageView(this);
                draft.addView(mini,lp(dp(48),dp(62))); load(mini,pages.get(current),150);
                gap(draft,12);
                LinearLayout detail=col();
                detail.addView(single("Continue scanning",17,TEXT,true),lp(FULL,AUTO));
                gap(detail,5); detail.addView(single(count(pages.size())+" in your draft",14,SUB,false),lp(FULL,AUTO));
                draft.addView(detail,grow()); draft.addView(icon(R.drawable.ic_next,GREEN),lp(dp(22),dp(22)));
                list.addView(action(draft,"Continue scanning",this::review),lp(FULL,dp(94)));
            }
            gap(list,24);
            TextView t=single("Recent PDFs",23,TEXT,true);
            t.setLetterSpacing(-.03f);
            list.addView(t,lp(FULL,AUTO)); gap(list,14);
            if(recent.isEmpty()) list.addView(single("Your saved PDFs will appear here.",14,SUB,false),lp(FULL,AUTO));
            for(History h:recent) {
                LinearLayout item=row(); pad(item,12,0);
                item.setBackground(round(WHITE,16,BORDER));
                ImageView file=icon(R.drawable.ic_file,GREEN); pad(file,10,10);
                file.setBackground(round(PALE,12,0)); item.addView(file,lp(dp(44),dp(44)));
                gap(item,12);
                LinearLayout detail=col();
                detail.addView(single(h.name,16,TEXT,true),lp(FULL,AUTO));
                gap(detail,5);
                detail.addView(single(count(h.count)+"   ·   "+stamp(h.time,"d MMM, h:mm a"),13,SUB,false),lp(FULL,AUTO));
                item.addView(detail,grow());
                item.addView(icon(R.drawable.ic_next,SUB),lp(dp(20),dp(20)));
                list.addView(action(item,h.name,()->savedOptions(h,false)),lp(FULL,dp(76)));
                gap(list,10);
            }
            root.addView(scroll,fill());
        }
        gap(root,12);
        if(pages.isEmpty()) {
            root.addView(button("Scan a page",R.drawable.ic_camera,true,()->capture(-1)),lp(FULL,dp(56)));
            gap(root,10);
            root.addView(button("Import photos",R.drawable.ic_photo,false,()->pick(-1)),lp(FULL,dp(54)));
        } else {
            root.addView(button("Add to draft",R.drawable.ic_add,true,()->choose(-1)),lp(FULL,dp(56)));
        }
        gap(root,14);
        LinearLayout privacy=row();
        privacy.addView(icon(R.drawable.ic_lock,SUB),lp(dp(14),dp(14))); gap(privacy,6);
        privacy.addView(label("Saved on this device",13,SUB,false),lp(AUTO,AUTO));
        root.addView(privacy,lp(FULL,dp(22))); gap(root,14);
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
        go(REVIEW,12);
        Page p=pages.get(current);
        header("Review pages",this::home,R.drawable.ic_dots,"Page options",this::options);
        FrameLayout preview=new FrameLayout(this);
        preview.setBackground(round(0xffe6ece7,18,0));
        ImageView photo=new ImageView(this); pad(photo,14,14); photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.addView(photo,box(FULL,FULL,CENTER)); load(photo,p,1350);
        TextView position=label((current+1)+" / "+pages.size(),13,WHITE,true);
        position.setBackground(round(0xc91b3933,12,0)); pad(position,10,5);
        FrameLayout.LayoutParams pos=box(AUTO,AUTO,Gravity.BOTTOM|Gravity.START);
        pos.setMargins(dp(10),0,0,dp(10)); preview.addView(position,pos);
        ImageView expand=icon(R.drawable.ic_expand,WHITE); pad(expand,9,9);
        expand.setBackground(round(0xc91b3933,12,0));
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
            tile.setBackground(round(i==current?PALE:WHITE,11,i==current?GREEN:BORDER));
            ImageView img=new ImageView(this); pad(img,5,5); img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            tile.addView(img,box(FULL,FULL,CENTER)); load(img,pages.get(i),150);
            TextView num=label(""+(i+1),11,WHITE,true);
            num.setBackground(round(i==current?GREEN:0xc02f4741,6,0)); pad(num,4,2);
            FrameLayout.LayoutParams idx=box(AUTO,AUTO,Gravity.BOTTOM|Gravity.START);
            idx.setMargins(dp(3),0,0,dp(3)); tile.addView(num,idx);
            action(tile,"Page "+(i+1),()->{ current=index; persist(); review(); });
            tile.setSelected(i==current);
            strip.addView(tile,lp(dp(54),dp(70)));
            if(i==current) scroller.post(()->scroller.scrollTo(tile.getLeft()-scroller.getWidth()/2+tile.getWidth()/2,0));
        }
        gap(strip,8);
        ImageView add=icon(R.drawable.ic_add,GREEN); add.setBackground(round(PALE,11,0)); pad(add,14,16);
        strip.addView(action(add,"Add another page",()->choose(-1)),lp(dp(54),dp(70)));
        root.addView(scroller,lp(FULL,dp(72)));
        gap(root,6);
        LinearLayout toolbar=row();
        toolbar.addView(tool("Retake",R.drawable.ic_camera,TEXT,()->capture(current)),grow());
        toolbar.addView(tool("Crop",R.drawable.ic_crop,TEXT,this::crop),grow());
        toolbar.addView(tool("Rotate",R.drawable.ic_rotate,TEXT,()->edit(p.rotate())),grow());
        LinearLayout ink=tool(p.ink?"Color":"B&W",R.drawable.ic_ink,p.ink?GREEN:TEXT,()->edit(p.filter()));
        toolbar.addView(ink,grow());
        toolbar.addView(tool("Delete",R.drawable.ic_trash,RED,this::delete),grow());
        root.addView(toolbar,lp(FULL,dp(70))); gap(root,10);
        LinearLayout controls=row();
        controls.addView(button("Add page",R.drawable.ic_add,false,()->choose(-1)),grow()); gap(controls,10);
        controls.addView(button("Save PDF",R.drawable.ic_save,true,this::namePdf),grow());
        root.addView(controls,lp(FULL,dp(54))); gap(root,16);
    }
    private void zoom() {
        go(ZOOM,8);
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
            go(CROP,10);
            CropView editor=new CropView(this,b,p.corners);
            header("Adjust corners",this::review,R.drawable.ic_undo,"Reset crop",()->{
                editor.corners=Page.full(); editor.invalidate();
            });
            root.addView(label("Drag the handles to the edges of the paper.",14,SUB,false),lp(FULL,dp(44)));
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
        new AlertDialog.Builder(this).setTitle("Page "+(current+1)).setItems(choices,(dialog,i)->{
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
        }).show();
    }
    private void delete() {
        confirm("Delete page "+(current+1)+"?","This removes the page from your draft. Original gallery photos are kept.","Delete",()->{
            Page old=pages.remove(current); thumbs.remove(old);
            current=Math.max(0,Math.min(current,pages.size()-1));
            persist(); old.file.delete(); review();
        });
    }
    private void choose(int target) {
        new AlertDialog.Builder(this).setTitle("Add pages")
            .setItems(new String[]{"Use camera","Import photos"},(d,i)->{ if(i==0) capture(target); else pick(target); }).show();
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
            new AlertDialog.Builder(this).setTitle("Camera unavailable")
                .setMessage("You can choose an existing picture instead.")
                .setPositiveButton("Import",(d,i)->pick(target)).setNegativeButton("Cancel",null).show();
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
        cover.setClickable(true); cover.setFocusable(true); cover.setBackgroundColor(0xeef7f8f5);
        cover.addView(new ProgressBar(this),lp(dp(42),dp(42))); gap(cover,14);
        cover.addView(label(message,16,TEXT,true),lp(FULL,AUTO));
        blocker=cover; frame.addView(cover,box(FULL,FULL,CENTER));
        worker.execute(()->{
            try {
                T result=job.call();
                runOnUiThread(()->{
                    if(isDestroyed()) return;
                    frame.removeView(cover); blocker=null; done.accept(result);
                });
            } catch(Exception|OutOfMemoryError e) {
                runOnUiThread(()->{
                    if(isDestroyed()) return;
                    frame.removeView(cover); blocker=null;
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
        input.setTextSize(17); input.setTextColor(TEXT);
        input.setHint("Document name");
        body.addView(input,lp(FULL,dp(54))); gap(body,6);
        TextView meta=label(count(pages.size())+"  ·  "+(Build.VERSION.SDK_INT>=29?"Downloads / PageMint":"Choose a folder next"),14,SUB,false);
        meta.setGravity(LEFT); body.addView(meta,lp(FULL,AUTO));
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Save PDF").setView(body)
            .setPositiveButton("Save",null).setNegativeButton("Cancel",null).show();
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
            recent.add(0,h);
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
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle(fresh?"PDF saved":h.name)
                .setView(content).setNegativeButton(fresh?"Done":"Close",null).create();
        LinearLayout actions=row();
        actions.addView(button("Open",R.drawable.ic_file,true,()->{ dlg.dismiss(); launch(h,false); }),grow());
        gap(actions,10);
        actions.addView(button("Share",R.drawable.ic_share,false,()->{ dlg.dismiss(); launch(h,true); }),grow());
        content.addView(actions,lp(FULL,dp(50)));
        if(!fresh) dlg.setButton(AlertDialog.BUTTON_NEUTRAL,"Remove from list",(d,i)->{ recent.remove(h); persist(); home(); });
        dlg.show();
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
