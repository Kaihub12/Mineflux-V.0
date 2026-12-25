package br.com.mineflux.client.projection;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

/**
 * Read-only canonical, uncompressed ZIP of bounded baseline JPEGs.
 * Local optional cosmetic, no audio, files are never extracted and nothing goes over the network.
 * Open and frame decode off render-thread. Keeps only the small validated offsets, not decoded frames.
 */
public final class ProjectionVideo implements AutoCloseable {
    public static final int WIDTH = 480, HEIGHT = 416, FPS = 12, MAX_FRAMES = 1800;
    public static final int MAX_FRAME_BYTES = 128 * 1024, MAX_ZIP_BYTES = 80 * 1024 * 1024;
    private static final int CENTRAL = 0x02014b50, LOCAL = 0x04034b50, END = 0x06054b50;
    private static final String MANIFEST = "manifest.properties";
    private static final String PREFIX = "format=1\nwidth=480\nheight=416\nfps=12\nframes=";

    private record Entry(long dataOffset, int size, long crc) {}
    private final FileChannel file;
    private final Entry[] frames;
    private final long size;
    private ProjectionVideo(FileChannel file, Entry[] frames, long size) {
        this.file = file; this.frames = frames; this.size = size;
    }
    public int width() { return WIDTH; }
    public int height() { return HEIGHT; }
    public int fps() { return FPS; }
    public int frames() { return frames.length; }
    // Intended opt-in scope: do not follow aliases, including directory symlinks or
    // junctions above the file. No extraction, no network, final open is NOFOLLOW.
    static void requireUnaliased(Path path) throws IOException {
        Path absolute=path.toAbsolutePath().normalize();
        if(!absolute.equals(absolute.toRealPath())) throw new IOException("Projection path is redirected");
    }
    public static ProjectionVideo open(Path path) throws IOException {
        requireUnaliased(path);
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Missing or unsafe projection video");
        FileChannel file = FileChannel.open(path, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
        boolean success = false;
        try {
            // Canonical STORED ZIP profile permits exact sequential local and central bounds:
            // no ZIP64, splits, preamble, footer/comment, arbitrary flags, symlinks, extra fields or descriptors.
            long size = file.size();
            need(size >= 22 && size <= MAX_ZIP_BYTES, "ZIP file size");
            long endPos = size - 22;
            ByteBuffer end = read(file, endPos, 22);
            need(end.getInt(0) == END && u16(end,4) == 0 && u16(end,6) == 0 && u16(end,20) == 0, "ZIP footer");
            int count = u16(end,8);
            need(count >= 2 && count <= MAX_FRAMES+1 && u16(end,10) == count, "ZIP count");
            long centerBytes = u32(end,12), center = u32(end,16);
            need(center > 0 && centerBytes <= (long)count*80 && center+centerBytes == endPos, "ZIP directory bounds");
            long nextCentral = center, nextLocal = 0;
            Entry[] entries = new Entry[count-1];
            for (int index=0; index<count; index++) {
                checkInterrupted();
                String expected = index==0 ? MANIFEST : String.format(Locale.ROOT,"frames/%05d.jpg",index-1);
                byte[] name = expected.getBytes(StandardCharsets.US_ASCII);
                int nameLen = name.length;
                long local = nextLocal;
                need(nextCentral + 46 + nameLen <= endPos, "ZIP entry header bounds");
                ByteBuffer c = read(file,nextCentral,46+nameLen);
                need(c.getInt(0)==CENTRAL && u16(c,6)==20 && u16(c,8)==0 && u16(c,10)==0, "ZIP entry flags/method");
                need(u16(c,28)==nameLen && u16(c,30)==0 && u16(c,32)==0 && u16(c,34)==0 && u32(c,42)==local,"ZIP noncanonical entry");
                // Python zip writes DOS create_system 0, but Java-created tests use platform 0 too.
                int os = u16(c,4) >>> 8;
                long attributes=u32(c,38);
                long unixType=(attributes >>> 16) & 0170000;
                need(os==0 && (attributes & (0x10 | 0x08))==0 && (unixType==0 || unixType==0100000), "ZIP entry type");
                for (int i=0;i<nameLen;i++) need(c.get(46+i)==name[i],"Unexpected ZIP name/order");
                long crc=u32(c,16), bytes=u32(c,24);
                need(bytes==u32(c,20) && bytes>0 && bytes<=(index==0?128:MAX_FRAME_BYTES),"ZIP entry byte limit");
                need(local+30+nameLen+bytes<=center,"ZIP local bounds");
                ByteBuffer h=read(file,local,30+nameLen);
                need(h.getInt(0)==LOCAL && u16(h,4)==20 && u16(h,6)==0 && u16(h,8)==0,"ZIP local flags/method");
                need(u32(h,14)==crc && u32(h,18)==bytes && u32(h,22)==bytes && u16(h,26)==nameLen && u16(h,28)==0,"ZIP local mismatch");
                for (int i=0;i<nameLen;i++) need(h.get(30+i)==name[i],"ZIP local name");
                long dataOffset=local+30+nameLen;
                Entry entry=new Entry(dataOffset,(int)bytes,crc);
                byte[] data=entryBytes(file,entry);
                if (index==0) {
                    String actual=new String(data,StandardCharsets.US_ASCII);
                    need(actual.equals(PREFIX+(count-1)+"\n"),"Noncanonical manifest");
                } else {
                    // Inspect and decode every frame once on the worker, one bounded frame at a time.
                    // This rejects broken JPEGs before a local installation is declared playable.
                    BufferedImage img=decode(data);
                    img.flush();
                    entries[index-1]=entry;
                }
                nextCentral+=46+nameLen;
                nextLocal=dataOffset+bytes;
            }
            need(nextCentral==endPos && nextLocal==center && file.size()==size,"ZIP hidden entries/trailing bytes or file changed");
            ProjectionVideo video=new ProjectionVideo(file,entries,size);
            success=true;
            return video;
        } finally {
            if (!success) file.close();
        }
    }
    /** One frame only. Call off-thread, no arbitrary names, no cache or audio. */
    public synchronized BufferedImage frame(int idx) throws IOException {
        if (idx<0 || idx>=frames.length) throw new IOException("Frame index out of range");
        if (!file.isOpen() || size!=file.size()) throw new IOException("Projection file closed or changed");
        checkInterrupted();
        return decode(entryBytes(file,frames[idx]));
    }
    @Override public synchronized void close() throws IOException {file.close();}

    private static byte[] entryBytes(FileChannel f, Entry e) throws IOException {
        // All lengths checked before allocation. CRC verified again for in-place file edits.
        byte[] b=read(f,e.dataOffset,e.size).array();
        CRC32 crc=new CRC32(); crc.update(b);
        need(crc.getValue()==e.crc,"ZIP CRC mismatch");
        return b;
    }
    private static ByteBuffer read(FileChannel f,long at,int len)throws IOException {
        ByteBuffer b=ByteBuffer.allocate(len).order(ByteOrder.LITTLE_ENDIAN);
        while(b.hasRemaining()) {
            checkInterrupted();
            int n=f.read(b,at+b.position());
            if(n<=0) throw new EOFException("Truncated projection package");
        }
        return b.flip();
    }
    private static int u16(ByteBuffer b,int p){return Short.toUnsignedInt(b.getShort(p));}
    private static long u32(ByteBuffer b,int p){return Integer.toUnsignedLong(b.getInt(p));}
    private static void need(boolean valid,String message)throws IOException {
        if(!valid) throw new IOException(message);
    }
    private static void checkInterrupted()throws IOException {
        if(Thread.currentThread().isInterrupted()) throw new IOException("Projection loading cancelled");
    }

    private static BufferedImage decode(byte[] jpeg)throws IOException {
        checkInterrupted();
        preflight(jpeg);
        ImageReader reader=null;
        Iterator<ImageReader> rs=ImageIO.getImageReadersByFormatName("JPEG");
        // No third party image codecs. Java 21's bundled desktop JPEG reader.
        while(rs.hasNext()) {
            ImageReader r=rs.next();
            if("java.desktop".equals(r.getClass().getModule().getName())) {reader=r;break;}
            r.dispose();
        }
        need(reader!=null,"Built-in JPEG reader unavailable");
        try(MemoryCacheImageInputStream stream=new MemoryCacheImageInputStream(new ByteArrayInputStream(jpeg))) {
            reader.setInput(stream,true,true);
            need(reader.getWidth(0)==WIDTH && reader.getHeight(0)==HEIGHT,"JPEG reader dimensions changed");
            boolean[] warning={false};
            reader.addIIOReadWarningListener((r,m)->warning[0]=true);
            BufferedImage img=reader.read(0);
            if(img==null || warning[0] || img.getWidth()!=WIDTH || img.getHeight()!=HEIGHT) {
                if(img!=null) img.flush();
                throw new IOException("Invalid JPEG frame");
            }
            return img;
        } catch (RuntimeException ex) {
            throw new IOException("JPEG decode failed",ex);
        } finally {reader.dispose();}
    }

    /** Narrow baseline JPEG profile; metadata/progressive/CMYK/multiple scans are not accepted. */
    static void preflight(byte[] b)throws IOException {
        need(b.length>=128 && b.length<=MAX_FRAME_BYTES && u(b,0)==255 && u(b,1)==216,"JPEG bytes/SOI");
        int p=2, quant=0, dc=0, ac=0, headerCount=0;
        int[] qFor={-1,-1,-1};
        boolean jfif=false, sof=false;
        while(p+4<=b.length) {
            need(++headerCount<=16 && u(b,p)==255,"JPEG header limit");
            int marker=u(b,p+1), length=be16(b,p+2);
            p+=4;
            int last=p+length-2;
            need(length>=2 && last<=b.length,"JPEG truncated segment");
            if(marker==0xe0) {
                need(!jfif && length==16 && u(b,p)==74 && u(b,p+1)==70 && u(b,p+2)==73 &&
                     u(b,p+3)==70 && u(b,p+4)==0 && u(b,p+12)==0 && u(b,p+13)==0,"JPEG metadata");
                jfif=true;
            } else if(marker==0xdb) {
                need((last-p)%65==0 && last>p,"JPEG quantization");
                while(p<last) {
                    int id=u(b,p++);
                    need(id<=3 && (quant & (1<<id))==0,"JPEG quantization id");
                    quant|=1<<id;
                    for(int k=0;k<64;k++) need(u(b,p++)!=0,"JPEG quantization zero");
                }
            } else if(marker==0xc4) {
                while(p<last) {
                    need(p+17<=last,"JPEG Huffman header");
                    int id=u(b,p++);
                    need((id&0xec)==0,"JPEG Huffman id");
                    int bit=1<<(id&3), symbols=0, slots=1;
                    for(int k=0;k<16;k++) {
                        int n=u(b,p++);symbols+=n;
                        slots=slots*2-n;
                        need(slots>=0,"JPEG oversubscribed Huffman");
                    }
                    need(symbols>0 && symbols<=256 && p+symbols<=last && slots>0,"JPEG Huffman count");
                    if((id & 16)==0) {need((dc&bit)==0,"JPEG duplicate DC");dc|=bit;}
                    else {need((ac&bit)==0,"JPEG duplicate AC");ac|=bit;}
                    p+=symbols;
                }
            } else if(marker==0xc0) {
                need(!sof && length==17 && u(b,p)==8 && be16(b,p+1)==HEIGHT && be16(b,p+3)==WIDTH && u(b,p+5)==3,"JPEG baseline dimensions");
                for(int k=0;k<3;k++) {
                    int q=p+6+3*k;
                    need(u(b,q)==k+1,"JPEG component id");
                    int sampling=u(b,q+1);
                    need(k==0?(sampling==0x11||sampling==0x21||sampling==0x22):sampling==0x11,"JPEG sampling");
                    qFor[k]=u(b,q+2);need(qFor[k]<=3,"JPEG component quantization");
                }
                sof=true;
            } else if(marker==0xda) {
                need(jfif && sof && quant!=0 && dc!=0 && ac!=0 && length==12 && u(b,p)==3,"JPEG scan header");
                for(int k=0;k<3;k++) {
                    int i=p+1+k*2, id=u(b,i), tables=u(b,i+1);
                    need(id==k+1 && (tables&0xcc)==0 && (dc & 1<<(tables>>4))!=0 &&
                         (ac & 1<<(tables&15))!=0 && (quant & 1<<qFor[k])!=0,"JPEG scan tables");
                }
                need(u(b,p+7)==0 && u(b,p+8)==63 && u(b,p+9)==0,"JPEG baseline scan");
                // Exactly one entropy scan, stuffed FF bytes, then EOI. No arbitrary trailing content.
                for(p=last;p<b.length;p++) {
                    if(u(b,p)!=255) continue;
                    need(++p<b.length,"JPEG missing EOI");
                    int m=u(b,p);
                    if(m==0) continue;
                    need(m==217 && p==b.length-1,"JPEG noncanonical entropy/EOI");
                    return;
                }
                throw new IOException("JPEG truncated entropy");
            } else {throw new IOException("JPEG marker outside baseline profile");}
            p=last;
        }
        throw new IOException("JPEG missing image data");
    }
    private static int u(byte[] b,int p){return Byte.toUnsignedInt(b[p]);}
    private static int be16(byte[] b,int p){return u(b,p)*256+u(b,p+1);}
}
