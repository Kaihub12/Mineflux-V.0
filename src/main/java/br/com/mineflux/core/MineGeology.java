package br.com.mineflux.core;

/** Casca da rocha à vista atrás da guarda; a máquina e o poço são outras camadas. */
final class MineGeology {
    @FunctionalInterface interface Opening { boolean skip(int x,int h,int z); }
    private static final Opening NONE=(x,h,z)->false;

    private MineGeology(){}

    static boolean within(int x,int h,int z){
        int r=Math.max(Math.abs(x),Math.abs(z));
        return r>MineLayout.ROOM&&r<MineLayout.SCENIC_ROOM
                &&h>=3&&h<MineLayout.SCENIC_CEIL-MineLayout.FLOOR;
    }

    static void build(MineLayout.Mine mine,HubLayout.Sink sink){ build(mine,sink,NONE); }

    /** A abertura do tema recebe coordenadas locais e não pode expandir o envelope. */
    static void build(MineLayout.Mine mine,HubLayout.Sink sink,Opening opening){
        int ox=mine.originX(),variant=mine.ordinal();
        int last=MineLayout.SCENIC_ROOM-1;
        int height=MineLayout.SCENIC_CEIL-MineLayout.FLOOR;
        for(int x=-last;x<=last;x++)for(int z=-last;z<=last;z++){
            int r=Math.max(Math.abs(x),Math.abs(z));
            if(r<=MineLayout.ROOM)continue;
            double a=Math.atan2(z,x);
            // Cabeceiras escuras alternadas com janelas de estrutura, sem perfil octogonal igual nas oito salas.
            double buttress=Math.sin(3*a+variant*.52)+.47*Math.cos(5*a+variant*.32);
            double swell=2*Math.sin(x*.48-z*.31+variant)+1.1*Math.sin(.7*z+variant*.57);
            int roof=31+(int)Math.round(swell);
            if(!within(x,3,z))continue;
            for(int h=3;h<height;h++){
                if(z<0&&Math.abs(x)<=5&&h<=24)continue; // Câmera de chegada continua vendo o fundo.
                if(opening.skip(x,h,z))continue;
                double raw=20.2-buttress*.78+.62*Math.sin(h*.26+a*4+variant);
                // Nervuras finas e alguns ombros. Os trechos de volta vazios revelam a contenção externa.
                int edge=(int)Math.round(raw);
                if(h<13&&buttress>1.17)edge--;
                if(h>=roof&&buttress>.63)edge=Math.min(edge,buttress>1.21?16:18);
                // Um único leito cruza os bordos entre as ombreiras, em vez de fechar a parede atrás delas.
                if(buttress>-.55&&Math.abs(NexusStrata.layer(x,h-19,z)-.5)<.59)edge=Math.min(edge,19);
                boolean deepWindow=buttress<-.35&&h>=8&&h<=25
                        &&Math.sin(a*7+variant*.51+h*.11)<.35;
                if(deepWindow||r<edge)continue;
                String m=vein(mine,x,h,z);
                sink.set(ox+x,MineLayout.FLOOR+h,z,m);
            }
        }
    }

    private static String vein(MineLayout.Mine mine,int x,int h,int z){
        int shift=45+mine.ordinal()*17;
        double layer=NexusStrata.layer(x+shift,h-18,z-shift/3);
        int bed=Math.floorMod((int)Math.floor(layer),12);
        if(Math.abs(layer-2.5)<.65 && (NexusStrata.speckle(x,h,z)<46))
            return "minecraft:"+switch(mine){
                case GLACIAL -> "calcite"; case MAGMA -> "smooth_basalt";
                case ABYSSAL, COSMIC, FLUX -> "crying_obsidian"; case CRYSTAL -> "amethyst_block";
                case RADIOACTIVE, IRON -> "tuff";
            };
        if(bed<3)return "minecraft:tuff";
        if(bed<5)return "minecraft:cobbled_deepslate";
        return layer<0?"minecraft:deepslate":"minecraft:andesite";
    }
}
