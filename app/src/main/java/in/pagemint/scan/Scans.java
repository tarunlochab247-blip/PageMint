package in.pagemint.scan;

import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import androidx.exifinterface.media.ExifInterface;
import android.net.Uri;
import android.os.Environment;
import android.provider.*;
import java.io.*;
import java.util.UUID;
import java.util.List;

final class Scans {
    static final int LIMIT=2400;
    static File folder(Context c) { return new File(c.getFilesDir(),"draft"); }

    private static InputStream open(Context c,Uri uri) throws IOException {
        InputStream in=c.getContentResolver().openInputStream(uri);
        if(in==null) throw new IOException("Image unavailable");
        return new BufferedInputStream(in);
    }
    private static Bitmap decode(Context c,Uri uri,int max) throws IOException {
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inJustDecodeBounds=true;
        try(InputStream in=open(c,uri)) { BitmapFactory.decodeStream(in,null,opts); }
        if(opts.outWidth<=0 || opts.outHeight<=0) throw new IOException("Unsupported image");
        opts.inJustDecodeBounds=false;
        opts.inSampleSize=1;
        while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>max*1.45)
            opts.inSampleSize*=2;
        opts.inPreferredConfig=Bitmap.Config.ARGB_8888;
        try(InputStream in=open(c,uri)) {
            Bitmap b=BitmapFactory.decodeStream(in,null,opts);
            if(b==null) throw new IOException("Unable to read photo");
            return b;
        }
    }
    // Normalize the camera orientation once and strip metadata, including GPS.
    static Page ingest(Context c,Uri uri) throws IOException {
        int orient=1;
        try(InputStream in=open(c,uri)) {
            orient=new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);
        } catch(IOException | RuntimeException ignored) { }
        Bitmap b=decode(c,uri,LIMIT);
        Matrix m=new Matrix();
        switch(orient) {
            case 2: m.setScale(-1,1); break;
            case 3: m.setRotate(180); break;
            case 4: m.setScale(1,-1); break;
            case 5: m.setRotate(90); m.postScale(-1,1); break;
            case 6: m.setRotate(90); break;
            case 7: m.setRotate(-90); m.postScale(-1,1); break;
            case 8: m.setRotate(-90); break;
        }
        float k=Math.min(1f,(float)LIMIT/Math.max(b.getWidth(),b.getHeight()));
        m.postScale(k,k);
        Bitmap upright=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);
        if(upright!=b) b.recycle();
        if(upright.hasAlpha()) {
            Bitmap opaque=Bitmap.createBitmap(upright.getWidth(),upright.getHeight(),Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(opaque);
            canvas.drawColor(Color.WHITE);
            canvas.drawBitmap(upright,0,0,null);
            upright.recycle();
            upright=opaque;
        }
        File dir=folder(c);
        if(!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Storage unavailable");
        File file=new File(dir,UUID.randomUUID()+".jpg");
        try(OutputStream out=new BufferedOutputStream(new FileOutputStream(file))) {
            if(!upright.compress(Bitmap.CompressFormat.JPEG,94,out)) throw new IOException("Cannot store image");
        } catch(IOException e) {
            file.delete(); throw e;
        } finally { upright.recycle(); }
        return new Page(file);
    }
    static Bitmap source(Context c,Page p,int max) throws IOException {
        return decode(c,Uri.fromFile(p.file),max);
    }
    private static float length(float[] a,int i,int j) {
        return (float)Math.hypot(a[i]-a[j],a[i+1]-a[j+1]);
    }
    static Bitmap render(Context c,Page p,int max) throws IOException {
        Bitmap source=source(c,p,max);
        try {
            float[] from=new float[8];
            for(int i=0;i<8;i+=2) {
                int j=(i+8-2*p.turns)%8;
                from[i]=p.corners[j]*source.getWidth();
                from[i+1]=p.corners[j+1]*source.getHeight();
            }
            float width=Math.max(length(from,0,2),length(from,6,4));
            float height=Math.max(length(from,2,4),length(from,0,6));
            float k=Math.min(1,(float)max/Math.max(width,height));
            int w=Math.max(1,Math.round(k*width)), h=Math.max(1,Math.round(k*height));
            Matrix transform=new Matrix();
            if(!transform.setPolyToPoly(from,0,new float[]{0,0,w,0,w,h,0,h},0,4))
                throw new IOException("Invalid crop");
            Bitmap dest=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(dest);
            canvas.drawColor(Color.WHITE);
            Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            if(p.ink) {
                float[] values={.36f,1.16f,.12f,0,-78, .36f,1.16f,.12f,0,-78,
                        .36f,1.16f,.12f,0,-78, 0,0,0,1,0};
                paint.setColorFilter(new ColorMatrixColorFilter(values));
            }
            canvas.drawBitmap(source,transform,paint);
            return dest;
        } finally { source.recycle(); }
    }
    private static JpegPdf.Photo encode(Context c,Page page) throws IOException {
        if(page.turns==0 && !page.ink && java.util.Arrays.equals(page.corners,Page.full())) {
            BitmapFactory.Options info=new BitmapFactory.Options();
            info.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(page.file.getPath(),info);
            return new JpegPdf.Photo(java.nio.file.Files.readAllBytes(page.file.toPath()),info.outWidth,info.outHeight);
        }
        Bitmap image=render(c,page,LIMIT);
        try {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            if(!image.compress(Bitmap.CompressFormat.JPEG,91,bytes)) throw new IOException("Cannot encode page");
            return new JpegPdf.Photo(bytes.toByteArray(),image.getWidth(),image.getHeight());
        } finally { image.recycle(); }
    }
    static Uri save(Context c,List<Page> pages,String displayName,Uri destination) throws IOException {
        ContentResolver cr=c.getContentResolver();
        boolean downloads=destination==null;
        if(downloads && android.os.Build.VERSION.SDK_INT>=29) {
            ContentValues meta=new ContentValues();
            meta.put(MediaStore.MediaColumns.DISPLAY_NAME,displayName);
            meta.put(MediaStore.MediaColumns.MIME_TYPE,"application/pdf");
            meta.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/PageMint/");
            meta.put(MediaStore.MediaColumns.IS_PENDING,1);
            destination=cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,meta);
        }
        if(destination==null) throw new IOException("No destination");
        boolean saved=false;
        try {
            OutputStream raw=cr.openOutputStream(destination,"wt");
            if(raw==null) throw new IOException("Cannot open file");
            try(OutputStream out=new BufferedOutputStream(raw)) {
                new JpegPdf(out).write(pages.size(),i->encode(c,pages.get(i)));
            }
            if(downloads && android.os.Build.VERSION.SDK_INT>=29) {
                ContentValues publish=new ContentValues();
                publish.put(MediaStore.MediaColumns.IS_PENDING,0);
                if(cr.update(destination,publish,null,null)<1) throw new IOException("Cannot publish PDF");
            }
            saved=true;
            return destination;
        } finally {
            if(!saved && downloads) try { cr.delete(destination,null,null); } catch(RuntimeException ignored) {}
        }
    }
    static String displayName(Context c,Uri u,String fallback) {
        try(Cursor q=c.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) {
            if(q!=null && q.moveToFirst() && !q.isNull(0)) return q.getString(0);
        } catch(RuntimeException ignored) { }
        return fallback;
    }
}
