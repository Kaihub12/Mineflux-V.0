package br.com.mineflux.client;

public final class TestsLayoutContractTest{
    private static int count;
    private static void require(boolean b,String why){count++;if(!b)throw new AssertionError(why);}
    private static void rect(TestsLayout l,TestsLayout.Rect r){
        require(r.w()>0&&r.h()>0,"positive");
        require(r.x()>=l.x()&&r.right()<=l.x()+l.w(),"horizontal bounds");
        require(r.y()>=l.y()&&r.bottom()<=l.y()+l.h(),"vertical bounds");
    }
    public static void main(String[] args){
        for(int w=120;w<=1300;w+=7)for(int h=112;h<=720;h+=3){
            var l=TestsLayout.fit(w,h);
            for(var row:new TestsLayout.Rect[]{l.category(),l.navigation()}){
                var a=l.edgeLeft(row);var b=l.center(row);var c=l.edgeRight(row);
                rect(l,a);rect(l,b);rect(l,c);require(a.right()<b.x()&&b.right()<c.x(),"control overlap");
            }
            for(var row:new TestsLayout.Rect[]{l.actions(),l.footer()}){
                var a=l.wide(row);var b=l.narrow(row);rect(l,a);rect(l,b);require(a.right()<b.x(),"footer overlap");
            }
            require(l.category().bottom()<=l.navigation().y(),"category/nav overlap");
            require(l.navigation().bottom()<=l.statusY(),"navigation/status overlap");
            require(l.statusY()+9<=l.actions().y(),"status/actions overlap");
            require(l.actions().bottom()<=l.footer().y(),"actions/footer overlap");
            if(l.summary())require(l.infoY()+20<=l.statusY(),"summary/status overlap");
            if(l.details()){
                require(l.objectiveY()+10*l.objectiveRows()<=l.objectiveNav().y(),"goal paging overlap");
                require(l.objectiveNav().bottom()<=l.statusY(),"pagination/status overlap");
            }
        }
        System.out.println("PASS TESTES layout: "+count+" assertions");
    }
}
