import br.com.mineflux.core.ExtractionHudSpace;

/** Verifica a faixa lógica antes de desenhar na pose que já escala o HUD existente. */
public final class ExtractionHudSpaceTest {
    private static void check(boolean good,String why){if(!good)throw new AssertionError(why);}
    public static void main(String[] args){
        int x=6,y=66,line=11;
        var landscape=ExtractionHudSpace.fit(x,y,260,310,line);
        check(landscape.width()==206&&landscape.rowCount()==7,"cabe no perfil largo, sem crescer eternamente");
        var compact=ExtractionHudSpace.fit(x,y,136,109,line);
        check(compact.width()==124&&compact.rowCount()==3,"desenha sinal e tipos compactos");
        check(x+compact.width()+6<=136&&y+10+compact.rowCount()*line<=109,"não sobrepõe coluna nem tutorial");
        var shortBox=ExtractionHudSpace.fit(x,y,130,88,line);
        check(shortBox.rowCount()==1,"pode manter a linha curta");
        check(ExtractionHudSpace.fit(x,y,111,300,line).width()==99,"permite uma instrução curta em janela pequena");
        check(ExtractionHudSpace.fit(x,y,86,300,line).rowCount()==0,"largura estreita demais não sobrepõe dados");
        check(ExtractionHudSpace.fit(x,y,240,80,line).width()==0,"sem área acima do hotbar, mantém o HUD original");
        check(ExtractionHudSpace.fit(x,y,240,64,line).width()==0,"limite inferior já alcançado");
        check(ExtractionHudSpace.fit(x,y,240,300,0).rowCount()==0,"font inválida não provoca divisão");
        System.out.println("Faixa de extração: 9 verificações de largura, escala lógica e convivência com os outros painéis.");
    }
}
