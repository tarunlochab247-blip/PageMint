package in.pagemint.scan;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** The system camera receives a temporary grant for just one random capture file. */
public final class CaptureProvider extends ContentProvider {
    static final String AUTH = BuildConfig.APPLICATION_ID + ".capture";
    static Uri uri(String name) { return Uri.parse("content://" + AUTH + "/" + name); }
    static File file(Context c, String name) {
        if (name == null || !name.matches("[0-9a-f-]{36}\\.jpg")) throw new SecurityException();
        return new File(c.getCacheDir(), name);
    }
    private File resolve(Uri u) {
        if (!AUTH.equals(u.getAuthority()) || u.getPathSegments().size()!=1) throw new SecurityException();
        return file(getContext(),u.getLastPathSegment());
    }
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { resolve(u); return "image/jpeg"; }
    @Override public ParcelFileDescriptor openFile(Uri u,String mode) throws FileNotFoundException {
        File f = resolve(u);
        if (!f.isFile()) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.parseMode(mode));
    }
    @Override public Cursor query(Uri u,String[] p,String s,String[] a,String order) {
        File f=resolve(u);
        if(p==null) p=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor rows=new MatrixCursor(p);
        MatrixCursor.RowBuilder r=rows.newRow();
        for(String key:p) {
            if(OpenableColumns.DISPLAY_NAME.equals(key)) r.add(f.getName());
            else if(OpenableColumns.SIZE.equals(key)) r.add(f.length());
            else r.add(null);
        }
        return rows;
    }
    @Override public Uri insert(Uri u,ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u,ContentValues v,String s,String[] a) { return 0; }
    @Override public int delete(Uri u,String s,String[] a) { return 0; }
}
