import br.com.mineflux.client.MinePlannerInput;
import br.com.mineflux.client.MinePlannerInput.Key;

public final class MinePlannerInputTest {
    private static int checks;

    public static void main(String[] args) {
        var input=new MinePlannerInput();
        for(Key key:Key.values()){
            check(input.firstPress(key),"fresh controls reach the screen");
            check(!input.firstPress(key),"held controls cannot reopen, close or confirm the next layer");
            input.release(key);
            check(input.firstPress(key),"release restores deliberate input");
            input.release(key);
        }
        check(input.firstPress(Key.ENTER),"select or open preview");
        check(input.firstPress(Key.ESCAPE),"Escape can back out while Enter is still held");
        input.release(Key.ESCAPE);
        check(!input.firstPress(Key.ENTER),"changing focus or layer cannot re-arm held Enter");
        input.release(Key.ENTER);
        check(input.firstPress(Key.ENTER),"new Enter may act on the now-focused control");
        check(input.firstPress(Key.NUMPAD_ENTER),"numpad is a distinct physical key");
        check(!input.firstPress(Key.NUMPAD_ENTER),"numpad repetition is also suppressed");
        System.out.println("Planejador teclado: "+checks+" verificações de pressão, repetição e soltura.");
    }

    private static void check(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
        checks++;
    }
}
