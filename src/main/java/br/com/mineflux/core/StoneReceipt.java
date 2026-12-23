package br.com.mineflux.core;

import static br.com.mineflux.core.Infinity.*;
import static br.com.mineflux.core.PowerField.*;
import static java.lang.Math.*;

/**
 * Resposta visual de uma extração já confirmada, em coordenadas do mundo.
 * Nunca consulta o mundo, escolhe alvos ou produz itens/entidades. O primeiro sprite
 * é a ação inteira em miniatura: até a menor cota conserva a leitura principal.
 */
public final class StoneReceipt {
    public static int duration(int gem){return switch(gem){case REALITY->14;case SOUL->18;case MIND->8;default->0;};}
    public static int demand(int gem){return switch(gem){case REALITY->8;case SOUL->7;case MIND->6;default->0;};}

    /** x/y/z: bloco confirmado. Âncora: punho na Alma, eco registrado no impacto da Mente. */
    public static void draw(int gem,double age,int budget,double x,double y,double z,
            double anchorX,double anchorY,double anchorZ,int seed,boolean hasEcho,Sink out){
        int span=duration(gem), count=min(budget,demand(gem));
        if(count<=0 || !Double.isFinite(age) || age<0 || age>=span)return;
        double t=age/span, bearing=rand(seed,317)*2*PI;
        switch(gem){
            case REALITY -> {
                // O espaço deixado pelo bloco conserva o contorno de um cubo. O Éter
                // desfia suas quinas, dobra a matéria para dentro e a condensa num fragmento.
                double fold=smooth((t-.16)/.62), end=1-smooth((t-.78)/.22);
                double rising=.24*smooth((t-.46)/.54);
                boolean condensed=t>.69;
                out.sprite(x,y+rising,z,condensed?.20*(1-.45*t):.50-.20*fold,
                        condensed?0xffbab1:0xc21b31,.94*end,condensed?SHARD:AETHER,bearing-.34+1.9*fold);
                for(int i=1;i<count;i++){
                    // Alterna as camadas inferior/superior antes de preencher o contorno.
                    int corner=(i*5+seed)&7;
                    double ox=(corner&1)==0?-.38:.38, oy=(corner&2)==0?-.38:.38, oz=(corner&4)==0?-.38:.38;
                    double twist=(.84+rand(i,seed)*.38)*sin(PI*fold), spread=1-fold*.93;
                    double cx=(ox*cos(twist)-oz*sin(twist))*spread, cz=(ox*sin(twist)+oz*cos(twist))*spread;
                    out.sprite(x+cx,y+oy*spread+rising,z+cz,(.23+.12*sin(PI*t))*(1-.50*fold),
                            (i&1)==0?0xdd2949:0xff796e,(.82-.20*fold)*end,AETHER,bearing+i*.93+fold*2.6);
                }
            }
            case SOUL -> {
                // Duas fitas âmbar levantam a essência do minério. O último arco encaixa no punho.
                double fade=1-smooth((t-.86)/.14);
                double dx=anchorX-x,dy=anchorY-y,dz=anchorZ-z;
                double h=hypot(dx,dz),sx=h>.001?-dz/h:cos(bearing),sz=h>.001?dx/h:sin(bearing);
                for(int i=0;i<count;i++){
                    double lag=i==0?0:((i+1)/2)*.043;
                    double p=smooth((t-lag)/(1-lag)), hump=sin(PI*p);
                    double wing=i==0?0:((i&1)==0?-1:1);
                    double sway=hump*(.18*sin(2*PI*p+bearing)+wing*.10);
                    out.sprite(x+dx*p+sx*sway,y+dy*p+hump*(.46+.07*wing),z+dz*p+sz*sway,
                            i==0?.24+.065*hump:.115+(i&1)*.025,
                            i==0?0xffbd54:((i&1)==0?0xe96d1f:0xffdb87),
                            (i==0?.94:.68)*fade,i==0?SPECTER:(i%3==0?GLOW:SPECTER),bearing+wing*.27+hump*.36);
                }
            }
            case MIND -> {
                // Foco psíquico, não um disparo em um inimigo. Só se liga a uma ferramenta
                // caso seu alvo e sua rodada coincidam com o recibo enviado pelo servidor.
                double end=1-smooth((t-.56)/.44);
                out.sprite(x,y,z,.20+.12*sin(PI*t),0xffe79b,.94*end,PSYCH,bearing);
                for(int i=1;i<count;i++){
                    double u=(i-.5)/(count-1);
                    if(hasEcho && i==1){
                        // Um único ribbon entre as duas coordenadas reais, mesmo com cota = 2.
                        out.beam(anchorX,anchorY,anchorZ,x,y,z,.037*(1-.55*t),0xffe37a,.92*end,PSYCH);
                    }else if(hasEcho){
                        double p=Math.clamp(.18+u*.78+.13*t,0,1);
                        out.sprite(anchorX+(x-anchorX)*p,anchorY+(y-anchorY)*p,anchorZ+(z-anchorZ)*p,
                                .055+.026*sin(u*PI),i==1?0xfff5cc:0xfbd05b,.83*end,GLOW,0);
                    }else{
                        double a=i*2.39996+bearing, r=.13+.13*t;
                        out.sprite(x+r*cos(a),y+.5*r*sin(a*2),z+r*sin(a),.058,0xffc33c,.59*end,SPARK,a);
                    }
                }
            }
        }
    }
    private StoneReceipt(){}
}
