import br.com.mineflux.client.NexusResumeHint;
import br.com.mineflux.client.NexusResumeHint.Action;
import br.com.mineflux.core.NexusNavigation.Target;

/** Sem cliente gráfico: matriz de preferências, estágios e encaixe da legenda. */
public final class NexusResumeHintTest {
    private static int checks;
    private static void check(boolean ok,String label){checks++;if(!ok)throw new AssertionError(label);}
    public static void main(String[] args){
        for(var target:Target.values()){
            check(NexusResumeHint.action(true,false,true,target,false)==(target==Target.SELL?Action.RECEIPT:Action.GUIDE),
                    "atalho coerente com o destino "+target);
            check(NexusResumeHint.action(false,false,true,target,false)==Action.NONE,"HUD fora de vista");
            check(NexusResumeHint.action(true,true,true,target,false)==Action.NONE,"não duplica minimapa ativo");
            check(NexusResumeHint.action(true,false,false,target,true)==Action.NONE,"opt-out vale após venda e com marca");
        }
        check(NexusResumeHint.action(true,false,true,null,true)==Action.GUIDE,"venda concluída sem marca abre ajuda, não inventa destino");
        check(NexusResumeHint.action(true,false,true,null,false)==Action.NONE,"nenhuma rota em sincronização/sem destino");
        check(NexusResumeHint.inlineFits(94,78),"linha inteira no limite de largura");
        check(!NexusResumeHint.inlineFits(94,79),"dois campos antes de truncar atalho");
        check(!NexusResumeHint.inlineFits(15,0),"preserva margem na coluna estreita");
        System.out.printf("Retomada sem minimapa: %d verificações de preferências, etapa e largura.%n",checks);
    }
}
