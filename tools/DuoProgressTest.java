import br.com.mineflux.core.*;
import java.util.UUID;

public class DuoProgressTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        var a=UUID.randomUUID();var b=UUID.randomUUID();var c=UUID.randomUUID();
        var book=new DuoInvites();
        check(book.create(a,a,0,0)==null && book.create(a,b,8,0)==null);
        for(int i=0;i<8;i++){
            var o=book.create(a,b,i,100);
            check(o!=null && book.create(c,b,i,101)==null && book.create(a,c,i,101)==null);
            check(book.remove(a,o.token(),true,102)==null && book.remove(c,o.token(),true,102)==null);
            check(book.remove(b,o.token(),true,700)==null);
            check(book.remove(a,o.token(),false,701)==o && book.get(b)==null);
            var next=book.create(b,a,i,800);
            check(book.remove(a,o.token(),true,810)==null);
            check(book.remove(a,next.token(),true,820)==next && book.get(a)==null && book.get(b)==null);
            check(book.remove(a,next.token(),true,821)==null);
        }
        var p=ProgressionData.EMPTY.gainExperience(80).state();
        for(int i=2;i<=100;i++){
            var gain=p.gainExperience(AdminProgress.missing(p,i));
            check(gain.state().level()==i && gain.state().experience()==0);
            check(gain.state().skillPoints()==i-1+i/10 && gain.rewardCoins()>0);
            check(AdminProgress.missing(gain.state(),i)==0);
        }
        var kit=GearLoadout.EMPTY;
        for(var g:Gear.values()){
            kit=AdminProgress.raise(kit,g,5);
            check(kit.level(g)==5 && AdminProgress.raise(kit,g,1).equals(kit));
        }
        int[] counts={800,51,0,0,0,0};
        check(AdminProgress.gems(counts,6)&&Infinity.stage(counts)==6&&counts[0]==800&&counts[1]==51);
        check(!AdminProgress.gems(counts,3));
        System.out.println("Duplas privadas e evolução: 8 minas, expiração, recusa, isolamento, níveis 2 a 100, arsenal e joias.");
    }
}
