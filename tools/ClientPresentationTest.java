package br.com.mineflux.client;

/** Medições de geometria e movimento em pixels lógicos, sem depender do renderer. */
public final class ClientPresentationTest {
    private static int checks;
    private static void check(boolean condition,String detail){
        if(!condition)throw new AssertionError(detail);
        checks++;
    }

    private static void checkPerformance(int width,int height){
        var p=PerformanceLayout.fit(width,height);
        final int textHeight=9;
        int lastBottom=0;
        for(int i=0;i<6;i++){
            check(p.textY(i)>=lastBottom,"sobreposição na linha "+i+" em "+width+"x"+height);
            lastBottom=p.textY(i)+textHeight;
        }
        for(int i=0;i<3;i++){
            check(p.buttonY(i)>=lastBottom,"sobreposição no botão "+i);
            lastBottom=p.buttonY(i)+PerformanceLayout.BUTTON_HEIGHT;
        }
        check(p.statusY()>=lastBottom,"status sobre os botões");
        check(p.statusY()+12+textHeight<=height,"rodapé fora da tela");
        check(p.buttonWidth()>0&&p.buttonX()>=0&&p.buttonX()+2*p.buttonWidth()+6<=width,"largura dos botões");
    }

    public static void main(String[] args){
        for(int scale=1;scale<=4;scale++)checkPerformance(1280/scale,720/scale);
        checkPerformance(320,240);
        var first=ArcanaRevealMotion.at(0,false);
        for(double t:new double[]{0,.15,.325,.64,.65,1.4,2.59,3.39}){
            var m=ArcanaRevealMotion.at(t,false);
            check(m.equals(first)&&m.faceUp()&&m.scale()==1&&m.spin()==0,"modo reduzido não está estático em "+t);
        }
        var opening=ArcanaRevealMotion.at(0,true);
        check(!opening.faceUp()&&opening.scale()==1&&opening.spin()==0,"início da animação mudou");
        var turning=ArcanaRevealMotion.at(.325,true);
        check(turning.faceUp()&&turning.scale()<=.04f&&turning.spin()==.325,"virada normal incorreta");
        var face=ArcanaRevealMotion.at(.7,true);
        check(face.faceUp()&&face.scale()==1&&face.spin()==.7,"fim da virada normal incorreto");
        System.out.println("ClientPresentationTest: "+checks+" verificações de layout e movimento.");
    }
}
