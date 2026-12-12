package in.pagemint.scan;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Writes one A4 sheet per JPEG. Only offsets and the current image are held in memory. */
final class JpegPdf {
    interface Source { Photo read(int index) throws IOException; }
    static final class Photo {
        final byte[] jpeg;
        final int width, height;
        Photo(byte[] jpeg, int width, int height) {
            this.jpeg=jpeg; this.width=width; this.height=height;
        }
    }
    private final OutputStream stream;
    private long position;
    private long[] offsets;
    JpegPdf(OutputStream stream) { this.stream=stream; }
    private void bytes(byte[] b) throws IOException { stream.write(b); position+=b.length; }
    private void put(String s) throws IOException { bytes(s.getBytes(StandardCharsets.ISO_8859_1)); }
    private void start(int id) throws IOException {
        offsets[id]=position;
        put(id+" 0 obj\n");
    }
    void write(int count, Source source) throws IOException {
        if(count<=0) throw new IOException("There are no pages");
        offsets=new long[3+count*3];
        put("%PDF-1.4\n%\u00e2\u00e3\u00cf\u00d3\n");
        start(1);
        put("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");
        start(2);
        put("<< /Type /Pages /Count "+count+" /Kids [");
        for(int i=0;i<count;i++) put((3+i*3)+" 0 R ");
        put("] >>\nendobj\n");
        for(int i=0;i<count;i++) sheet(3+i*3,source.read(i));
        long xref=position;
        put("xref\n0 "+offsets.length+"\n0000000000 65535 f \n");
        for(int i=1;i<offsets.length;i++)
            put(String.format(Locale.US,"%010d 00000 n \n",offsets[i]));
        put("trailer\n<< /Size "+offsets.length+" /Root 1 0 R >>\nstartxref\n"+xref+"\n%%EOF\n");
        stream.flush();
    }
    private void sheet(int id, Photo photo) throws IOException {
        int w=photo.width, h=photo.height;
        if(w<=0 || h<=0 || photo.jpeg.length<4) throw new IOException("Unreadable page");
        int pw=w>h ? 842 : 595, ph=w>h ? 595 : 842;
        double scale=Math.min((pw-24.0)/w,(ph-24.0)/h);
        String content=String.format(Locale.US,"q\n%.4f 0 0 %.4f %.4f %.4f cm\n/Photo Do\nQ\n",
            w*scale,h*scale,(pw-w*scale)/2,(ph-h*scale)/2);
        start(id);
        put("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 "+pw+" "+ph+"]"
            +" /Resources << /XObject << /Photo "+(id+2)+" 0 R >> >> /Contents "+(id+1)+" 0 R >>\nendobj\n");
        start(id+1);
        put("<< /Length "+content.length()+" >>\nstream\n"+content+"endstream\nendobj\n");
        start(id+2);
        put("<< /Type /XObject /Subtype /Image /Width "+w+" /Height "+h
            +" /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length "+photo.jpeg.length+" >>\nstream\n");
        bytes(photo.jpeg);
        put("\nendstream\nendobj\n");
    }
}
