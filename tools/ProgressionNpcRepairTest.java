import br.com.mineflux.core.HubLayout;
import br.com.mineflux.core.NexusMaintenance;
import br.com.mineflux.core.ProgressionNpcRepair;
import br.com.mineflux.core.ProgressionNpcRepair.Action;

/** Pure contract of this NPC repair; does not simulate NeoForge entity load/persistence. */
public final class ProgressionNpcRepairTest {
    static void need(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static Action check(boolean ready,boolean old,boolean exists,boolean identity,boolean atTarget,boolean safe){
        return ProgressionNpcRepair.decide(ready,old,exists,identity,atTarget,()->safe);
    }
    public static void main(String[] args){
        var role=HubLayout.Role.PROGRESSION;
        var p=role.pos;
        var old=ProgressionNpcRepair.LEGACY;
        need(p.x()==65 && p.y()==65 && p.z()==-61,"âncora nominal alterada");
        need(old.x()==61 && old.y()==65 && old.z()==-63,"origem do save não corresponde ao v39");
        need((old.x()>>4)!=(p.x()>>4),"fixture deve atravessar fronteira de chunk");
        var oldAnchor=new NexusMaintenance.Anchor(NexusMaintenance.Kind.NPC,role.ordinal(),old.x(),old.y(),old.z());
        var newAnchor=new NexusMaintenance.Anchor(NexusMaintenance.Kind.NPC,role.ordinal(),p.x(),p.y(),p.z());
        need(oldAnchor.uuid(37).equals(newAnchor.uuid(37)) && oldAnchor.tag().equals(newAnchor.tag()),"identidade da entidade mudou");
        need(!oldAnchor.uuid(36).equals(newAnchor.uuid(37)),"geração de entidade ignorada");
        boolean atOld=ProgressionNpcRepair.atAnchor(p,old.x()+.5,old.y(),old.z()+.5);
        boolean atCurrent=ProgressionNpcRepair.atAnchor(p,p.x()+.5,p.y(),p.z()+.5);
        need(!atOld && atCurrent,"detecção de posição incorreta");
        need(!ProgressionNpcRepair.atAnchor(p,Double.NaN,65,-60.5),"posição não finita aceita");
        // Inaccessible/pending source or destination cannot cause creation.
        need(check(false,true,false,false,false,true)==Action.WAIT,"destino descarregado");
        need(check(true,false,false,false,false,true)==Action.WAIT,"origem antiga pendente");
        // Existing IDs, including unrelated or malformed ones, are not replaced.
        need(check(true,true,true,false,false,true)==Action.WAIT,"entidade sem identidade correta");
        need(check(true,true,true,true,atOld,false)==Action.WAIT,"espaço obstruído/ocupado");
        need(check(true,true,false,false,false,false)==Action.WAIT,"spawn em espaço inseguro");
        need(check(true,true,true,true,atOld,true)==Action.MOVE,"não reparou NPC persistido");
        need(check(true,false,true,true,atOld,true)==Action.MOVE,"entidade conhecida não precisa recarregar origem");
        need(check(true,true,true,true,atCurrent,true)==Action.KEEP,"não idempotente após mover");
        need(check(true,true,false,false,false,true)==Action.SPAWN,"world novo sem NPC");
        need(check(true,true,true,true,atCurrent,false)==Action.KEEP,"NPC existente não é substituído");
        // A new NPC can only be created when both entities-ready checks, absence and safe destination agree.
        int choices=0;
        for(int m=0;m<64;m++){
            boolean ready=(m&1)!=0, prior=(m&2)!=0, present=(m&4)!=0, identity=(m&8)!=0, home=(m&16)!=0, safe=(m&32)!=0;
            int[] inspections={0};
            var action=ProgressionNpcRepair.decide(ready,prior,present,identity,home,()->{inspections[0]++;return safe;});
            need((action==Action.SPAWN)==(ready&&prior&&!present&&safe),"spawn duplicável/inseguro "+m);
            need((action==Action.MOVE)==(ready&&present&&identity&&!home&&safe),"mover entidade indevida "+m);
            if(!ready || present&&(!identity||home) || !present&&!prior)
                need(inspections[0]==0,"sonda de destino com origem/identidade pendente "+m);
            choices++;
        }
        System.out.println("NPC de progressão: UUID/tag preservados, reparo idempotente, "+choices+" combinações de reconciliação verificadas.");
    }
}
