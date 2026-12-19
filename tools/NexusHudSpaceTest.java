import br.com.mineflux.core.NexusHudSpace;

/** Contrato de ocupação reais em px de GUI, sem fingir que equivale a um teste gráfico. */
public final class NexusHudSpaceTest {
    private static int checks;
    private static void require(boolean value,String label){checks++;if(!value)throw new AssertionError(label);}
    public static void main(String[] args){
        var desktop=NexusHudSpace.fit(427,240,427,240,4,true); // 1280x720 / GUI 3
        require(desktop.rows()==4&&desktop.mapSize()==56&&desktop.progress(),"desktop: rota, mapa e progresso no mesmo cartão");
        var compact=NexusHudSpace.fit(213,120,213,120,4,true);
        require(compact.rows()>=2&&compact.mapSize()==0&&!compact.progress(),"janela compacta preserva texto antes de mapa/XP");
        require(NexusHudSpace.fit(400,240,400,240,3,false).mapSize()==0,"preferência do minimapa");
        require(NexusHudSpace.fit(320,180,36,180,3,true).width()==0,"placar ocupa coluna toda");
        for(int w:new int[]{80,120,213,320,427,640,960})for(int h:new int[]{80,112,120,155,180,240,360,540})
        for(int edge:new int[]{0,43,65,96,w/2,w-15,w})for(int tip:new int[]{12,h/4,h/3,h-76,h}){
            var v=NexusHudSpace.fit(w,h,edge,tip,4,true);
            if(v.width()==0){require(v.height()==0&&v.mapSize()==0&&v.rows()==0,"oculto consistente");continue;}
            int b=NexusHudSpace.Y+v.height(), r=NexusHudSpace.X+v.width();
            require(b<=h/2-5&&b<=h-52&&b<=tip-3,"não colide com mira/rodapé/tutorial");
            require(r<=edge-4&&r<=w/2-7,"fora do placar e centro");
            require(v.rows()>=1&&v.rows()<=4&&v.textWidth()>=40,"texto legível");
            if(v.mapSize()>0)require(v.mapSize()>=40&&v.textWidth()>=78,"sem espremer mapa ou texto");
        }
        System.out.println("NexusHUD: "+checks+" verificações de encaixe aprovadas.");
    }
}
