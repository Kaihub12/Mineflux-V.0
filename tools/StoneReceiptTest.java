import br.com.mineflux.core.*;
import static br.com.mineflux.core.Infinity.*;
import static br.com.mineflux.core.PowerField.*;
import java.util.ArrayList;

/** Teste geométrico dos eventos pós-extração; não substitui captura de um cliente NeoForge. */
public final class StoneReceiptTest {
    record Dot(double x,double y,double z,double r,int color,double alpha,int tile,double spin) {}
    static ArrayList<Dot> sample(int g,double t,int cap,boolean echo,double bx,double by,double bz,double ax,double ay,double az){
        var s=new ArrayList<Dot>();
        StoneReceipt.draw(g,t,cap,bx,by,bz,ax,ay,az,-17,echo,(x,y,z,r,c,a,k,q)->s.add(new Dot(x,y,z,r,c,a,k,q)));
        return s;
    }
    static ArrayList<Dot> draw(int g,double t,int cap,boolean echo){return sample(g,t,cap,echo,4,6,8,-2,7,2);}
    static void ok(boolean p,String reason){if(!p)throw new AssertionError(reason);}
    static double dist(Dot p,double x,double y,double z){return Math.hypot(Math.hypot(p.x-x,p.y-y),p.z-z);}
    public static void main(String[] args){
        for(int g:new int[]{POWER,SPACE,REALITY,SOUL,TIME,MIND})for(int q=0;q<31;q++)
            for(int f=0;f<StoneReceipt.duration(g)*8;f++){
                var s=draw(g,f/8.,q,true);
                ok(s.size()==Math.min(q,StoneReceipt.demand(g)),"cota");
                for(var p:s)ok(Double.isFinite(p.x+p.y+p.z+p.r+p.alpha+p.spin)&&p.r>0&&p.alpha>=0&&p.alpha<=1
                        &&p.tile>=0&&p.tile<MATERIALS,"material");
            }
        int notes=0;long last=Long.MIN_VALUE;
        for(int tick=0;tick<100;tick++)for(int gem:new int[]{POWER,SPACE,REALITY,SOUL,TIME,MIND})
            if(StoneReceipt.audible(gem,tick,last)){notes++;last=tick;}
        ok(notes==7 && !StoneReceipt.audible(POWER,2,15),"rajadas simultâneas: uma nota a cada 16 ticks, sem regressão");
        for(int bit:new int[]{0,TIME,ALL,-7})ok(!StoneReceipt.audible(bit,99,Long.MIN_VALUE),"nunca sobrepor Tempo/Estalo");
        for(int g:new int[]{0,ALL})ok(draw(g,1,24,true).isEmpty(),"só recibos do serviço");
        for(int g:new int[]{POWER,SPACE,REALITY,SOUL,TIME,MIND}){
            ok(draw(g,StoneReceipt.duration(g),3,true).isEmpty(),"fim");
            ok(draw(g,-1,3,true).isEmpty() && draw(g,Double.NaN,3,true).isEmpty(),"relógio inválido");
            var a=sample(g,3,8,true,0,0,0,2,2,2);
            var b=sample(g,3,8,true,4000,240,-2000,4002,242,-1998);
            for(int i=0;i<a.size();i++){
                var pa=a.get(i);var pb=b.get(i);
                ok(dist(pb,pa.x+4000,pa.y+240,pa.z-2000)<1e-9,"ancorar no bloco (não no mundo ou tela)");
            }
        }
        for(int g:new int[]{SPACE,TIME}){
            var pts=draw(g,3,5,false);int kind=g==SPACE?PORTAL:RUNE;
            ok(pts.getFirst().tile==kind && pts.getFirst().x==4 && pts.getFirst().z==8,"marca no ponto confirmado");
            ok(pts.equals(sample(g,3,5,false,4,6,8,402,90,-814)),"ponto da viagem não segue observador");
        }
        var power=draw(POWER,2,5,false);
        ok(power.size()==5 && power.getFirst().tile==FRACTURE && power.subList(1,5).stream().allMatch(p->p.tile==LIGHTNING),"fratura e quatro arestas");
        ok(power.equals(sample(POWER,2,5,false,4,6,8,902,-40,27)),"Poder nasce no minério, não segue o jogador");
        var early=draw(REALITY,0,8,false);var late=draw(REALITY,12,8,false);
        ok(early.getFirst().tile==AETHER && late.getFirst().tile==SHARD,"Éter condensa em matéria");
        ok(Math.abs(early.get(1).x-4)>Math.abs(late.get(1).x-4)+.24,"quinas recolhem");
        ok(early.equals(sample(REALITY,0,8,false,4,6,8,875,-401,22)),"Éter não aponta ao jogador");
        ok(dist(draw(SOUL,0,1,false).getFirst(),4,6,8)<1e-8,"essência parte do bloco");
        ok(dist(draw(SOUL,17.96,1,false).getFirst(),-2,7,2)<.01,"essência chega ao punho");
        for(var p:draw(MIND,2,6,false))ok(dist(p,4,6,8)<.31,"sem eco não inventa ligação");
        var linked=draw(MIND,2,6,true);ok(linked.getFirst().tile==PSYCH && dist(linked.get(1),4,6,8)>4,"foco no bloco e vínculo verdadeiro");
        int[] beams={0};
        Sink probe=new Sink(){
            public void sprite(double x,double y,double z,double r,int rgb,double alpha,int kind,double angle){}
            public void beam(double x,double y,double z,double X,double Y,double Z,double w,int rgb,double alpha,int kind){
                ok(x==-2 && y==7 && z==2 && X==4 && Y==6 && Z==8 && w>0 && alpha>0 && kind==PSYCH,"vínculo sem alvo fictício");
                beams[0]++;
            }
        };
        StoneReceipt.draw(MIND,1.5,1,4,6,8,-2,7,2,99,true,probe);
        StoneReceipt.draw(MIND,1.5,6,4,6,8,-2,7,2,99,false,probe);
        ok(beams[0]==0,"sem cota ou eco não deve haver feixe");
        StoneReceipt.draw(MIND,1.5,2,4,6,8,-2,7,2,99,true,probe);
        ok(beams[0]==1,"duas vagas bastam para o contato confirmado");
        System.out.println("Recibos das Joias: cotas 0–30, alcance local, fratura, dois pontos da viagem, Éter, retorno da Alma e vínculo confirmado da Mente OK.");
    }
}
