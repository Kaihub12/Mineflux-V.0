package br.com.mineflux.core;
import java.nio.ByteBuffer;
import java.nio.BufferUnderflowException;
import java.util.UUID;
import java.util.Objects;

/** S2C-only visual v1, for a proposed registration protocol 40. No gameplay fields or authority. */
public final class SnapWire {
 private SnapWire(){}
 public static long nextSerial(long last){return last<0||last==Long.MAX_VALUE?0:last+1;}
 public static final int VERSION=1, START=1, BATCH=2, END=3;
 public static final int CONTACT=18, LAST_AGE=46, END_AGE=47, ASH_TICKS=9, MAX_HITS=172, MAX_BATCH=6, MAX_PACKETS=31, MAX_BYTES=56;
 private static final int KEY_BYTES=42, REQUIRED=1|4|8|32, ALL=63;
 public record Key(long serial,UUID owner,UUID round){
  public Key{if(serial<=0||owner==null||round==null||round.equals(new UUID(0,0)))throw new IllegalArgumentException("key");}
 }
 public record Point(int x,int y,int z){
  public Point{if(x< -29_999_999||x>29_999_999||z< -29_999_999||z>29_999_999||y< -2048||y>2047)throw new IllegalArgumentException("position");}
  public Point offset(int packed){validateOffset(packed);return new Point(x+dx(packed),y+dy(packed),z+dz(packed));}
 }
 public sealed interface Message permits Start,Batch,End{Key key();}
 /** Face mapping fixed: 0 down,1 up,2 north,3 south,4 west,5 east. */
 public record Start(Key key,Point origin,int face,int effects) implements Message{
  public Start{Objects.requireNonNull(key);Objects.requireNonNull(origin);
   if(face<0||face>5||(effects&~ALL)!=0||(effects&REQUIRED)!=REQUIRED||origin.x< -29_999_994||origin.x>29_999_994||origin.z< -29_999_994||origin.z>29_999_994||origin.y< -2043||origin.y>2042)throw new IllegalArgumentException("gesture/face/position");}
 }
 public record Batch(Key key,int age,int[] offsets) implements Message{
  public Batch{Objects.requireNonNull(key);if(age<CONTACT||age>LAST_AGE||offsets==null||offsets.length<1||offsets.length>MAX_BATCH)throw new IllegalArgumentException("count/age");
   offsets=offsets.clone();for(int i=0;i<offsets.length;i++){validateOffset(offsets[i]);for(int j=0;j<i;j++)if(offsets[i]==offsets[j])throw new IllegalArgumentException("duplicate");}}
  public int count(){return offsets.length;} public int offset(int i){return offsets[i];}
  @Override public int[] offsets(){return offsets.clone();}
 }
 public record End(Key key,int age,boolean cancelled) implements Message{
  public End{Objects.requireNonNull(key);if(age<0||age>END_AGE||(!cancelled&&age<CONTACT))throw new IllegalArgumentException("end age");}
 }
 public static UUID roundUuid(String s){if(s==null||s.length()!=36)throw new IllegalArgumentException("round token");UUID id=UUID.fromString(s);if(!id.toString().equals(s))throw new IllegalArgumentException("round token");return id;}
 public static int offset(int x,int y,int z){if(x< -5||x>5||y< -5||y>5||z< -5||z>5)throw new IllegalArgumentException("offset");return ((x+5)<<8)|((y+5)<<4)|(z+5);}
 public static int dx(int p){return ((p>>>8)&15)-5;} public static int dy(int p){return ((p>>>4)&15)-5;} public static int dz(int p){return (p&15)-5;}
 public static int cell(int p){validateOffset(p);return (dx(p)+5)*121+(dy(p)+5)*11+dz(p)+5;}
 private static void validateOffset(int p){if(p<0||p>0xfff||dx(p)>5||dy(p)>5||dz(p)>5)throw new IllegalArgumentException("offset");}
 private static void uuid(ByteBuffer b,UUID u){b.putLong(u.getMostSignificantBits()).putLong(u.getLeastSignificantBits());}
 private static UUID uuid(ByteBuffer b){return new UUID(b.getLong(),b.getLong());}
 public static byte[] encode(Message msg){
  int kind=msg instanceof Start?START:msg instanceof Batch?BATCH:END;
  int size=KEY_BYTES+(msg instanceof Start?14:msg instanceof Batch hits?2+2*hits.count():2);
  var b=ByteBuffer.allocate(size);b.put((byte)VERSION).put((byte)kind).putLong(msg.key().serial());uuid(b,msg.key().owner());uuid(b,msg.key().round());
  switch(msg){
   case Start s -> b.putInt(s.origin.x).putInt(s.origin.y).putInt(s.origin.z).put((byte)s.face).put((byte)s.effects);
   case Batch h -> {b.put((byte)h.age).put((byte)h.count());for(int p:h.offsets)b.putShort((short)p);}
   case End e -> b.put((byte)e.age).put((byte)(e.cancelled?1:0));
  }
  return b.array();
 }
 public static Message decode(byte[] data){
  if(data==null||data.length<KEY_BYTES+2||data.length>MAX_BYTES)throw new IllegalArgumentException("size");
  var b=ByteBuffer.wrap(data);
  try{
   if(ubyte(b)!=VERSION)throw new IllegalArgumentException("version");int kind=ubyte(b);var key=new Key(b.getLong(),uuid(b),uuid(b));
   Message msg=switch(kind){
    case START -> {if(b.remaining()!=14)throw new IllegalArgumentException("start length");yield new Start(key,new Point(b.getInt(),b.getInt(),b.getInt()),ubyte(b),ubyte(b));}
    case BATCH -> {int age=ubyte(b),n=ubyte(b);if(n<1||n>MAX_BATCH||b.remaining()!=2*n)throw new IllegalArgumentException("batch length");
     int[] v=new int[n];for(int i=0;i<n;i++)v[i]=Short.toUnsignedInt(b.getShort());yield new Batch(key,age,v);}
    case END -> {if(b.remaining()!=2)throw new IllegalArgumentException("end length");int age=ubyte(b),flag=ubyte(b);if(flag>1)throw new IllegalArgumentException("end flag");yield new End(key,age,flag==1);}
    default -> throw new IllegalArgumentException("kind");};
   if(b.hasRemaining())throw new IllegalArgumentException("extra bytes");return msg;
  }catch(BufferUnderflowException e){throw new IllegalArgumentException("truncated",e);}
 }
 private static int ubyte(ByteBuffer b){return Byte.toUnsignedInt(b.get());}
}
