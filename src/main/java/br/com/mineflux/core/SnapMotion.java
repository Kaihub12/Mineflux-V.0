package br.com.mineflux.core;

/** Isolated Estalo presentation. The existing server cast is the only authority. No world
 * calls, raycasting, rewards, global effects, timer/receipt rewrites or gameplay callbacks.
 * Fitted display and applied channels are distinct: spent Space/Time do not regain effects. */
public final class SnapMotion {
    private SnapMotion(){}
    public static final int CONTACT=18, LENGTH=32, ASH_TICKS=9, MAX_PER_BLOCK=4;
    public enum Beat { IDLE, PRIME, CONVERGE, BRACE, RELEASE, RECOVER }
    public record Frame(Beat beat, int effects, boolean reduced, double age, float gather, float pinch, float crest) {
        /** Warm gem enclosure response; no flash, global screen effect or camera displacement. */
        public float appliedLight(int bit){
            if(!oneGem(bit) || (effects&bit)==0 || beat==Beat.IDLE)return 0;
            if(reduced)return .56f;
            int i=Integer.numberOfTrailingZeros(bit);
            double light=ramp(age,1+1.5*i,7+1.5*i)*(1-ramp(age,21,32));
            return (float)(.72*light+.22*crest);
        }
        public float idleLight(int bit) { // all six seated stones, including once-per-round spent
            return beat!=Beat.IDLE && oneGem(bit)? .16f:0;
        }
        /** The charge follows six carved channels and terminates at the fingertip contact. */
        public float channel(int bit){
            if(reduced || !oneGem(bit) || (effects&bit)==0)return 0;
            int i=Integer.numberOfTrailingZeros(bit);
            return (float)(ramp(age,1+1.6*i,12+0.4*i)*(1-ramp(age,16,CONTACT)));
        }
    }
    /** age of acknowledged ALL pose, not held key duration or client speculation.
     * At age 18 the rig makes contact; no ash ever generated here, even at the impact beat.
     * An aborted cast may still complete its tiny hand recovery; do not synthesize mined points.
     */
    public static Frame sample(double age,int appliedMask,boolean reduced,boolean confirmed){
        if(!confirmed || !Double.isFinite(age)||age<0||age>=LENGTH || (appliedMask&~Infinity.ALL)!=0 || (appliedMask&Infinity.POWER)==0)
            return new Frame(Beat.IDLE,0,reduced,0,0,0,0);
        if(reduced)return new Frame(Beat.BRACE,appliedMask,true,0,0,.65f,0);
        Beat beat=age<10?Beat.PRIME:age<15?Beat.CONVERGE:age<CONTACT?Beat.BRACE:age<22?Beat.RELEASE:Beat.RECOVER;
        float gather=(float)(ramp(age,2,15)*(1-ramp(age,CONTACT,22)));
        float pinch=(float)(ramp(age,5,15)*(1-ramp(age,CONTACT,20)));
        // Slow, local crest and decay; cannot foretell which blocks are going to be collected.
        float crest=(float)(ramp(age,16,CONTACT)*(1-ramp(age,20,26)));
        return new Frame(beat,appliedMask,false,age,gather,pinch,crest);
    }

    /**
     * Authored edge peeling followed by gravity-defying ash confined to a removed voxel and
     * its immediate air margin. XYZ are block offsets (sink coordinate origin = accepted voxel's
     * centre); origin must be the server-confirmed accepted position. No ghost solid geometry.
     * An adapter must give a residual quota from the EXISTING GemTraceBudget/MAX/LOW shared pool,
     * not allocate a second independent budget. Reduced motion/minimal profile produces 0.
     * 'confirmed' must originate from both events in SnapAcceptedBatch, never from a target list.
     */
    public static int acceptedAsh(int bx,int by,int bz,double age,int quota,
                                   boolean confirmed,boolean reduced,PowerField.Sink sink){
        if(!confirmed || reduced || sink==null || !Double.isFinite(age) || age<0 || age>=ASH_TICKS || quota<=0)return 0;
        int n=Math.min(MAX_PER_BLOCK,quota);
        int seed=bx*73856093 ^ by*19349663 ^ bz*83492791;
        double edge=PowerField.rand(seed,87)<.5?-1:1;
        // Begin along a single face's vertical edge, not an all-direction explosion.
        double travel=ramp(age,0,ASH_TICKS);
        double peel=ramp(age,0,2)*(1-ramp(age,6,ASH_TICKS));
        double y=-.40+.82*travel;
        double x=edge*(.42+.13*travel), z=.32-.62*PowerField.rand(seed,19);
        int emitted=0;
        // Readable first primitive survives low budget, not a copied screen flash.
        if(peel>0){
            sink.sprite(x,y,z,.10+.035*(1-travel),0xE5D8C9,.80*peel,PowerField.SHARD,edge*.3+travel*.8);
            emitted++;
        }
        for(int i=1;i<n;i++){
            double onset=.25+.52*i, f=ramp(age,onset,ASH_TICKS);
            double fade=ramp(age,onset,onset+1.4)*(1-ramp(age,7,ASH_TICKS));
            if(fade<=0)continue;
            double r=PowerField.rand(seed,i*17), h=PowerField.rand(seed,i*43), u=PowerField.rand(seed,i*137);
            sink.sprite(edge*(.37+.27*f)+(r-.5)*(.14+.20*f),
                    -.42+.64*h+f*(.23+.32*h),
                    (u-.5)*.84+.18*f*(r-.5),
                    .075+.095*PowerField.rand(seed,i*91)+f*.045,
                    i==1?0xF4E4CC:0x9F9994,.73*fade,
                    i==1?PowerField.SHARD:PowerField.ASH,(r-.5)*1.24+.55*f);
            emitted++;
        }
        return emitted;
    }
    private static boolean oneGem(int bit){return bit>0 && (bit&~Infinity.ALL)==0 && (bit&(bit-1))==0;}
    private static double ramp(double t,double a,double b){return PowerField.smooth((t-a)/(b-a));}
}
