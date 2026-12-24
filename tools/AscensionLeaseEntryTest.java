import br.com.mineflux.core.ascension.AscensionEncounter;
import br.com.mineflux.ascension.AscensionGate;
import static br.com.mineflux.core.ascension.AscensionEncounter.*;
public final class AscensionLeaseEntryTest {
    static int tested, failed;
    static void sample(double worldX,double worldZ){
        if(!AscensionGate.inArena(worldX,65,worldZ)||!AscensionGate.standing(Mark.ENTRY,worldX,worldZ))
            throw new AssertionError("invalid fixture");
        double dx=worldX-AscensionGate.CX,dz=worldZ-AscensionGate.CZ;
        var game=AscensionEncounter.begin(new Loadout(63,63,0),100);
        var one=game.tick(100,new Frame(dx,dz,true,false));
        var two=game.tick(101,new Frame(dx,dz,true,false));
        if(one!=Result.ACCEPTED||two!=Result.ACCEPTED||game.view().phase()!=Phase.PACT||game.takeProof().isPresent())failed++;
        tested++;
    }
    public static void main(String[] args){
        sample(.5,-47);
        for(int x=-15;x<=15;x++)for(int z=-15;z<=15;z++){
            double wx=.5+x*.05,wz=-47.5+z*.05;
            if(AscensionGate.inArena(wx,65,wz)&&AscensionGate.standing(Mark.ENTRY,wx,wz))sample(wx,wz);
        }
        if(failed!=0)throw new AssertionError(failed+"/"+tested+" actual admission samples failed");
        System.out.println("ASCENSION_ENTRY_OK "+tested+" fractional entry samples, each still in PACT on next tick.");
    }
}
