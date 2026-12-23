import br.com.mineflux.core.AtlasLayout;
import br.com.mineflux.core.GuideLayout;
import br.com.mineflux.core.HubLayout.Sector;
import br.com.mineflux.core.NexusPlan;

public final class R1WayfindingTest {
    public static void main(String[] args) {
        int checked=0,mismatches=0;
        for(int x=-128;x<=128;x++)for(int z=-128;z<=128;z++){
            Sector only=null;int n=0;
            for(var s:Sector.values())if(NexusPlan.islandContains(s,x,z)){only=s;n++;}
            if(n==1)for(double f:new double[]{0.0,0.5,0.99}){
                checked++;
                if(Sector.at(x+f,z+f)!=only)mismatches++;
            }
        }
        if(mismatches!=0)throw new AssertionError(mismatches+" HUD/region mismatches / "+checked);
        System.out.println("Sector ownership on sole physical foundation: "+checked+" checks, 0 mismatches");
        if(Sector.at(0.5,34.5)!=Sector.PLAZA)throw new AssertionError("initial landing");
        if(Sector.at(-42.5,8.5)!=Sector.ARCHIVE)throw new AssertionError("pavilion");
        int fits=0;
        for(int w:new int[]{160,240,320,427,640,960})for(int h:new int[]{100,135,180,240,360,540}){
            var layout=GuideLayout.help(w,h,false,false);
            int body=layout.footer().done().y()-layout.textY()-3;
            var fit=AtlasLayout.fit(layout.textWidth(),body);
            if(fit.pageSize()*GuideLayout.LINE_HEIGHT>body||fit.chartSize()>Math.min(128,body-2))throw new AssertionError("overlaps navigation");
            if(fit.chartSize()!=0&&(fit.chartSize()<56||layout.textWidth()-fit.textOffset()<120))
                throw new AssertionError("legend too small");
            if(GuideLayout.pages(30,fit.pageSize())*fit.pageSize()<30)throw new AssertionError("unreachable end of legend");
            fits++;
        }
        System.out.println("Atlas: "+fits+" layouts tested, text-only fallback / paging intact");
    }
}
