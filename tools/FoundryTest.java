import br.com.mineflux.core.*;
import static java.lang.Math.*;

final class FoundryTest {
    private static void check(boolean valid,String msg){
        if(!valid)throw new AssertionError(msg);
    }
    public static void main(String[] args){
        if(args.length>0){
            for(int t=0;t<480;t+=4){
                System.out.println("t "+t);
                Foundry.Boxes out=(x,y,z,w,h,d,a,c)->System.out.println(x+" "+y+" "+z+" "+w+" "+h+" "+d+" "+a+" "+c);
                Foundry.hub(out,t);
                Foundry.iron(out,t,t/480.);
            }
            return;
        }
        for(var m:MineLayout.Mine.values()){
            var contact=new MineAdmission.PortalContact();
            check(!contact.duo(m,false),"solo");
            check(contact.duo(m,true)&&contact.duo(m,false),"não entra sozinho ao soltar a tecla");
            check(contact.remind(0)&&!contact.remind(5)&&contact.remind(50),"intervalo da dica");
            check(!contact.duo(null,false)&&!contact.duo(m,false),"cancelamento");
            var center=MineLayout.portalCenter(m);
            for(int dx:new int[]{-1,1})
                check(MineLayout.hubPortal(center[0]+dx,65,center[1])==m,"largura do portal");
            var spawn=m.spawn();
            String[][] blocks=new String[2][3];
            MineLayout.buildRoom(m,(x,y,z,id)->{
                for(int i=0;i<2;i++)if(x==spawn.x()+i*2&&z==spawn.z()&&y>=64&&y<=66)blocks[i][y-64]=id;
            });
            for(var b:blocks)check(b[0]!=null&&!b[0].endsWith(":air")
                    && "minecraft:air".equals(b[1])&&"minecraft:air".equals(b[2]),"entrada "+m);
        }
        for(int tick=0;tick<480;tick++){
            int[] boxes={0};
            Foundry.Boxes validate=(x,y,z,w,h,d,a,c)->{
                check(Double.isFinite(x+y+z+w+h+d+a)&&w>0&&h>0&&d>0,"volume");
                check(y-abs(h*cos(a)/2)-abs(w*sin(a)/2)>2.2,"circulação");
                check(z>0?z-d/2>=17:z+d/2< -9,"distância do poço");
                boxes[0]++;
            };
            Foundry.hub(validate,tick);
            Foundry.iron(validate,tick,tick/479.);
            check(boxes[0]>230&&boxes[0]<400,"orçamento");
        }
        System.out.println("Dupla: opções e duas entradas livres em oito minas. Fundição: 480 ticks validados.");
    }
}
