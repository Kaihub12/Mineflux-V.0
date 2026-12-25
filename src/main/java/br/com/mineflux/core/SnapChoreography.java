package br.com.mineflux.core;

/** Estalo-only articulation in original model pixels/degrees. No other gesture or asset is changed. */
final class SnapChoreography {
    private static final double[] CONTACT={-5.99015,-13.5765,45.82966,88.75146,26.61624,70.09248,35.38367,-78.91769};
    private static final double[] RELEASE={8,8,64,60,30,-12,-10,-25};
    private static final double[] ZERO=new double[8], IZ=new double[5], IC={-10,-10,-10,-6.5,-4},
            PINKY={14,22,48,55,30}, RING={10,16,52,58,35};
    private static double ease(double x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    record Frame(double[] q,double[] index,double held,double idle){
        double digit(int j,int i){return j==0?PINKY[i]*held:j==1?RING[i]*held:j==2?q[i]:index[i];}
        double thumbZ(){return q[5];}
        double thumbY(){return q[6];}
        double thumbX(){return q[7];}
        double[] thumbPivot(double t){
            double w=1-idle,so=t<10?Math.sin(Math.PI*ease(t/10)):0,
                    sr=t>17.95&&t<19.5?Math.sin(Math.PI*ease((t-17.95)/1.55)):0;
            return new double[]{5.8-.06700*so-.15359*sr,.2-1.27854*w-.19712*so-.05178*sr,-w-.55385*so-.02589*sr};
        }
        double flexZ(int digit,double bend){return (digit==3&&bend<0?1.6:-1.65)*(1-idle);}
    }
    static Frame sample(double t){
        double idle=1-ease(t/2)*ease((32-t)/2),held=ease(t/9)*ease((32-t)/12);
        if(t>=10&&t<=17.95)return new Frame(CONTACT,IC,held,idle);
        if(t>=19.5&&t<=21)return new Frame(RELEASE,IZ,held,idle);
        double u,spin;double[] a,b,ia,ib,p,arc;
        if(t<10){u=ease(t/10);a=ZERO;b=CONTACT;ia=IZ;ib=IC;p=new double[]{3,1,.65};arc=new double[]{4,12,-26};spin=12;}
        else if(t<19.5){u=ease((t-17.95)/1.55);a=CONTACT;b=RELEASE;ia=IC;ib=IZ;p=new double[]{.6,1,2};arc=new double[]{0,0,-10};spin=12;}
        else {u=ease((t-21)/11);a=RELEASE;b=ZERO;ia=IZ;ib=IZ;p=new double[]{1,1,1};arc=new double[]{0,0,0};spin=0;}
        double s=Math.sin(Math.PI*u);double[] q=new double[8],ix=new double[5];
        for(int i=0;i<8;i++)q[i]=a[i]+(b[i]-a[i])*(i<5?u:Math.pow(u,p[i-5]))+(i==1?spin*s:0);
        for(int i=0;i<5;i++)ix[i]=ia[i]+(ib[i]-ia[i])*u+(i==0?arc[0]:i==1?arc[1]:arc[2]*(i==2?1:i==3?.65:.4))*s;
        // A brief opening avoids the native metacarpal seam when the contact closes.
        if(t<10){q[5]+=-6.57255*s-4*ease(t/.25)*ease((3-t)/1);q[6]+=-.35041*s;q[7]+=-3.97683*s;}
        if(t>17.95&&t<19.5){q[5]+=-1.16170*s;q[7]+=-3.83430*s;}
        if(t>21){double w=ease((t-26)/6);q[5]=RELEASE[5]*(1-w)-3*ease((t-27)/2)*ease((32-t)/2);q[6]=RELEASE[6]*(1-w);}
        return new Frame(q,ix,held,idle);
    }
    private SnapChoreography(){}
}
