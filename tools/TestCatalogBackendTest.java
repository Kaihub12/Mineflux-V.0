import br.com.mineflux.core.qa.*;
import br.com.mineflux.core.*;
public final class TestCatalogBackendTest {
    public static void main(String[] args){
        int accepted=0,manual=0;
        var ids=new java.util.HashSet<String>();
        for(var v:QaViews.all()){
            if(!ids.add(v.id())||!TestPolicy.validId(v.id())||v.id().isEmpty()||v.id().equals("__cancel"))
                throw new AssertionError("invalid id "+v.id());
            if(v.manual()){manual++;continue;}
            if(v.zone()!=QaViews.Zone.HUB&&v.zone()!=QaViews.Zone.SANCTUARY)
                throw new AssertionError("private dimension exposed "+v.id());
            if(!TestPolicy.validPose(v.x(),v.y(),v.z(),v.yaw(),v.pitch()))
                throw new AssertionError("not camera-safe "+v.id());
            if(v.zone()==QaViews.Zone.HUB&&!TestPolicy.safeHubCell((int)Math.floor(v.x()),(int)Math.floor(v.y()),(int)Math.floor(v.z())))
                throw new AssertionError("reward/portal trigger too near "+v.id());
            accepted++;
        }
        for(var mine:MineLayout.Mine.values()){
            int[] center=MineLayout.portalCenter(mine);
            if(TestPolicy.safeHubCell(center[0],HubLayout.FLOOR+1,center[1]))
                throw new AssertionError("portal accepted "+mine);
        }
        for(int[] site:HubLayout.secretSites()){
            if(TestPolicy.safeHubCell(site[0],site[1],site[2]))throw new AssertionError("secret accepted");
        }
        if(accepted<20||manual<15)throw new AssertionError("catalog truncated");
        System.out.println("TEST_CATALOG_PASS "+accepted+" transport whitelist, "+manual+" manual rows; all portal/secret triggers blocked");
    }
}
