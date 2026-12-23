package br.com.mineflux.core;

import static java.lang.Math.*;

/**
 * Prensa de bancada fixada no nicho norte da Ferro, atrás do guarda-corpo em z=-14.
 * Origem do desenho: (chamberX + .5, FLOOR, .5); a face do bloco z=-20 está em z local -19.5.
 * Nenhuma peça é um bloco, entidade, alvo de interação ou alteração do save.
 */
public final class IronFoundry {
    private static final double CX=-1.5;
    /** Envelope local do conjunto inteiro; usado também pelo descarte fora do campo de visão. */
    public static final double MIN_X=-4.66, MAX_X=1.66, MIN_Y=3.34, MAX_Y=6.36,
            MIN_Z=-19.50, MAX_Z=-18.07;
    private static final int IRON=0x403e3c, EDGE=0x675f54, SOOT=0x302c2a,
            COPPER=0x9c6849, PISTON=0xa69b83, OXIDE=0x675246,
            GLOW=0xe3aa58, FULL=0xff9758, OFF=0x514b42;

    private static void part(Foundry.Boxes b,double x,double y,double z,
                             double w,double h,double d,int color) {
        b.box(CX+x,y,z,w,h,d,0,color);
    }

    public static void draw(Foundry.Boxes b,double ticks,double fill) {
        // Duas consolas parafusadas na parede real, não uma moldura suspensa sobre o caminho.
        for(int side=-1;side<=1;side+=2) {
            double x=side*2.90;
            part(b,x,4.89,-19.42,.47,2.94,.16,IRON);
            part(b,x,3.58,-19.00,.48,.24,.84,EDGE);
            part(b,x,5.98,-19.13,.44,.23,.58,EDGE);
            for(int i=0;i<2;i++)
                part(b,x,i==0?3.67:6.19,-19.30,.17,.17,.12,PISTON);
        }
        part(b,0,3.73,-18.83,6.32,.29,1.14,IRON); // mesa inferior com profundidade real
        part(b,0,5.79,-18.92,6.22,.29,.66,IRON);
        part(b,0,5.95,-18.92,6.11,.08,.65,EDGE);
        for(int s=-1;s<=1;s+=2) {
            part(b,s*2.94,4.89,-18.88,.27,2.14,.39,EDGE);
            part(b,s*2.94,4.03,-18.85,.37,.19,.49,IRON);
        }

        // Volante de ferro fundido: aro sóbrio, travessas e um único contrapeso de cobre.
        double a=ticks*PI/60, cy=4.97;
        part(b,0,cy,-19.22,.71,.75,.56,EDGE); // mancal chumbado à parede norte
        b.box(CX,cy,-18.68,.26,.26,.58,a,OXIDE); // eixo contínuo do mancal até o cubo
        for(int i=0;i<16;i++) {
            double q=a+i*PI/8;
            b.box(CX+.91*cos(q),cy+.91*sin(q),-18.56,.19,.38,.24,q,IRON);
        }
        for(int i=0;i<3;i++)
            b.box(CX,cy,-18.54,1.68,.15,.18,a+i*PI/3,OXIDE);
        b.box(CX+.72*cos(a),cy+.72*sin(a),-18.49,.29,.42,.17,a,COPPER);
        b.box(CX,cy,-18.38,.38,.38,.22,a,PISTON);

        // Cabeçotes da mesma transmissão, em oposição de fase. O curso chega à matriz
        // sem atravessar a bancada; o pistão continua preso à caixa em qualquer fase.
        for(int s=-1;s<=1;s+=2) {
            double x=s*2.09,stroke=(1+s*sin(a))*.29;
            part(b,x,5.73,-18.77,1.02,.48,.66,IRON);
            part(b,x,5.68,-18.41,.78,.21,.13,COPPER);
            part(b,x,5.32-stroke/2,-18.66,.30,.43+stroke,.31,PISTON);
            part(b,x,5.10-stroke,-18.66,.85,.30,.60,EDGE);
            part(b,x,4.95-stroke,-18.64,.62,.13,.46,COPPER);
            part(b,x,4.06,-18.70,1.07,.40,.68,IRON);
            part(b,x,4.25,-18.70,.95,.08,.64,PISTON);
        }

        // A régua da mochila fica na face frontal da bancada, sem piscar ou depender só do matiz.
        // Marcas de quarto tornam a escala legível também quando quase vazia.
        part(b,0,3.63,-18.21,5.68,.58,.16,SOOT);
        int lit=(int)ceil(12*clamp(fill,0.0,1.0));
        for(int i=0;i<12;i++) {
            double x=(i-5.5)*.45;
            part(b,x,3.63,-18.105,.352,i<lit?.25:.12,.07,i<lit?(lit==12 && fill>=1?FULL:GLOW):OFF);
            if(i==2||i==5||i==8)part(b,x+.224,3.84,-18.111,.055,.09,.05,PISTON);
        }
    }

    private IronFoundry(){}
}
