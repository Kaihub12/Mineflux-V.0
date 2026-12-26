import br.com.mineflux.core.*;
import br.com.mineflux.core.qa.*;
import br.com.mineflux.core.world.*;
import java.util.*;
import java.nio.file.*;

/** Synthetic policy/geometry test. Never starts Minecraft or reads a save. */
class Nexus42CameraRoutesTest {
    static int checks;
    static void check(boolean value,String name){checks++; if(!value)throw new AssertionError(name);}
    static final String DIM=NexusRaizes42.DIMENSION,LEDGER="ab".repeat(32);
    static final UUID WORLD=new UUID(1,2),OWNER=new UUID(3,4);
    static final List<String> EXPECTED=List.of("v42_chegada","v42_fenda","v42_cartas","v42_mercado",
            "v42_portais","v42_arvore","v42_oficina","v42_evolucao","v42_templo");
    static NexusMigrationJournal.Snapshot snapshot(String hash,int count,NexusMigrationJournal.Phase phase,
            NexusMigrationJournal.Verification verification){
        return new NexusMigrationJournal.Snapshot(WORLD,OWNER,new NexusMigrationJournal.Plan(DIM,42,hash,count),
            NexusMigrationJournal.Origin.FRESH,"",LEDGER,phase,verification,count,count,
            phase==NexusMigrationJournal.Phase.HOLD?NexusMigrationJournal.HoldReason.OPERATOR:NexusMigrationJournal.HoldReason.NONE);
    }
    static Nexus42CameraRoutes.ServingEvidence evidence(String dim,UUID world,UUID owner,NexusMigrationJournal.Snapshot s,
            String l,boolean verified,boolean active){return new Nexus42CameraRoutes.ServingEvidence(dim,world,owner,s,l,verified,active);}
    static void deny(Nexus42CameraRoutes.ServingEvidence e,String label){for(String id:EXPECTED)
        check(Nexus42CameraRoutes.resolve(e,id,true,true,true).isEmpty(),label+"/"+id);}
    public static void main(String[] args) throws Exception {
        String hash=NexusRaizes42.digest(); int n=NexusRaizes42.chunks().size();
        var ready=NexusMigrationJournal.Phase.READY; var re=NexusMigrationJournal.Verification.REOPEN;
        var s=snapshot(hash,n,ready,re);
        var good=evidence(DIM,WORLD,OWNER,s,LEDGER,true,true);
        check(EXPECTED.equals(Nexus42CameraRoutes.ids()),"canonical closed order");
        var source=NexusRaizes42.inspectionPoints();
        var shape=NexusRaizes42.snapshot();
        var sensitive=Files.readAllLines(Path.of("tools/nexus42/anchors.tsv")).stream()
                .map(line->line.split(" ")).filter(f->Set.of("station_portal","approach_portal","secret").contains(f[0])).toList();
        check(sensitive.size()==20,"8 portal stations + 8 portal approaches + 4 secrets in candidate manifest");
        for(int i=0;i<EXPECTED.size();i++){
            String id=EXPECTED.get(i);var p=Nexus42CameraRoutes.resolve(good,id,true,true,true).orElseThrow();
            check(p.equals(source.get(i)),"complete coords AND angles from map "+id);
            int x=(int)Math.floor(p.x()), y=(int)p.y(), z=(int)Math.floor(p.z());
            check(shape.containsKey(new NexusRaizes42.Cell(x,y-1,z)),"candidate manifest floor occupied "+id);
            check(!shape.containsKey(new NexusRaizes42.Cell(x,y,z))&&!shape.containsKey(new NexusRaizes42.Cell(x,y+1,z)),
                    "candidate manifest feet/head empty "+id);
            for(String[] a:sensitive)
                check(Math.abs(x-Integer.parseInt(a[1]))>1||Math.abs(z-Integer.parseInt(a[3]))>1,
                        "not horizontally adjacent to declared candidate anchor "+a[0]+" at "+id);
            // Not proof of runtime trigger volumes, VoxelShapes, other entities, or role/permission. 
            check(QaViews.find(id).isEmpty(),"not v1 alias "+id);
            for(int flags=0;flags<7;flags++)check(Nexus42CameraRoutes.resolve(good,id,(flags&1)!=0,(flags&2)!=0,(flags&4)!=0).isEmpty(),"actor gates");
        }
        for(var old:QaViews.all())check(Nexus42CameraRoutes.resolve(good,old.id(),true,true,true).isEmpty(),"legacy denial:"+old.id());
        for(String id:new String[]{null,"","v42_","v42_CHEGADA","v42_chegada/..","x".repeat(300)})
            check(Nexus42CameraRoutes.resolve(good,id,true,true,true).isEmpty(),"unknown");
        deny(null,"absent evidence");
        deny(evidence(DIM,WORLD,OWNER,null,LEDGER,true,true),"absent journal");
        for(String wrong:new String[]{null,"mineflux:hub","mineflux:mines_v2","mineflux:sanctuary","minecraft:overworld"})
            deny(evidence(wrong,WORLD,OWNER,s,LEDGER,true,true),"wrong dimension");
        deny(evidence(DIM,OWNER,OWNER,s,LEDGER,true,true),"wrong world");
        deny(evidence(DIM,WORLD,WORLD,s,LEDGER,true,true),"wrong nonce");
        deny(evidence(DIM,WORLD,OWNER,s,"12".repeat(32),true,true),"wrong ledger");
        for(int k=0;k<3;k++)deny(evidence(DIM,WORLD,OWNER,s,LEDGER,(k&1)!=0,(k&2)!=0),"no independent authority");
        for(var invalid:List.of(snapshot(hash,n,ready,NexusMigrationJournal.Verification.INITIAL),
                snapshot(hash,n,NexusMigrationJournal.Phase.VERIFYING,re),snapshot(hash,n,NexusMigrationJournal.Phase.HOLD,re),
                snapshot(hash,n+1,ready,re),snapshot("34".repeat(32),n,ready,re)))
            deny(evidence(DIM,WORLD,OWNER,invalid,LEDGER,true,true),"unconfirmed journal");
        System.out.println("NEXUS42_MF_CAMERA_ROUTES_OK "+checks+" pure assertions; nine v42 positions and angles; no client, no authority created");
    }
}
