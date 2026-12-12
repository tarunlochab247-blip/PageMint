package in.pagemint.scan;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;
import javax.imageio.ImageIO;

/** JVM checks covering page order, A4 sizing, object offsets and failure paths. */
public final class PdfChecks {
    static void check(boolean ok) {
        if(!ok) throw new AssertionError();
    }
    static JpegPdf.Photo image(int i) throws IOException {
        int w=i==0?400:600,h=i==0?600:400;
        BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=img.createGraphics();
        g.setColor(i==0?Color.BLUE:Color.RED); g.fillRect(0,0,w,h); g.dispose();
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        ImageIO.write(img,"jpeg",bytes);
        return new JpegPdf.Photo(bytes.toByteArray(),w,h);
    }
    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.GERMANY);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        new JpegPdf(out).write(2,PdfChecks::image);
        String pdf=out.toString("ISO-8859-1");
        check(pdf.startsWith("%PDF-1.4") && pdf.endsWith("%%EOF\n"));
        check(pdf.contains("/Count 2 /Kids [3 0 R 6 0 R ]"));
        check(pdf.contains("/MediaBox [0 0 595 842]") && pdf.contains("/MediaBox [0 0 842 595]"));
        int table=Integer.parseInt(pdf.substring(pdf.lastIndexOf("startxref\n")+10).trim().split("\n")[0]);
        String[] xref=pdf.substring(table).split("\n");
        check(xref[0].equals("xref") && xref[1].equals("0 9"));
        for(int id=1;id<9;id++) {
            int offset=Integer.parseInt(xref[id+2].substring(0,10));
            check(pdf.startsWith(id+" 0 obj\n",offset));
        }
        if(args.length>0) Files.write(Paths.get(args[0]),out.toByteArray());
        try { new JpegPdf(out).write(0,PdfChecks::image); throw new AssertionError(); }
        catch(IOException expected) { check(expected.getMessage().contains("no pages")); }
        try {
            new JpegPdf(out).write(2,i->{ throw new IOException("unreadable"); });
            throw new AssertionError();
        } catch(IOException expected) { check(expected.getMessage().equals("unreadable")); }
        System.out.println("PDF checks passed");
    }
}
