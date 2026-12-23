import br.com.mineflux.core.DuoInvites;
import java.util.List;
import java.util.UUID;

public final class DuoCancellationTest {
    private static void need(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void checkLifecycle() {
        var host=UUID.randomUUID(); var guest=UUID.randomUUID();
        var unrelatedA=UUID.randomUUID(); var unrelatedB=UUID.randomUUID();
        var book=new DuoInvites();
        for (var ticking:List.of(host,guest)) {
            for (var mode:List.of("self-unavailable","other-unavailable","other-disconnected","expired")) {
                var untouched=book.create(unrelatedA,unrelatedB,1,100);
                var offer=book.create(host,guest,0,100);
                need(book.cancelUnavailable(ticking,true,true,true,true,101)==null,"válido deve permanecer");
                need(book.get(host)==offer && book.get(guest)==offer,"o livro perdeu o convite válido");
                boolean selfAvailable=!mode.equals("self-unavailable");
                boolean otherPresent=!mode.equals("other-disconnected");
                boolean otherAvailable=otherPresent && !mode.equals("other-unavailable");
                long now=mode.equals("expired")?offer.expires():102L;
                need(book.cancelUnavailable(ticking,true,selfAvailable,otherPresent,otherAvailable,now)==offer,
                        mode+" não cancelou no tick "+(ticking.equals(host)?"host":"guest"));
                need(book.get(host)==null && book.get(guest)==null,"liberação bilateral");
                need(book.get(unrelatedA)==untouched && book.get(unrelatedB)==untouched,"cancelamento afetou outra dupla");
                need(book.cancelUnavailable(ticking,true,false,false,false,now)==null,"cancelamento duplicado");
                need(book.remove(guest,offer.token(),true,now)==null,"aceite obsoleto após cancelamento");
                var replacement=book.create(host,guest,0,now+1);
                need(replacement!=null && !replacement.token().equals(offer.token()),"reconexão deve liberar novo convite");
                need(book.remove(guest,offer.token(),true,now+2)==null && book.get(host)==replacement,
                        "pacote antigo não interfere em convite novo");
                need(book.remove(guest,replacement.token(),true,now+2)==replacement,"somente novo aceite válido");
                need(book.remove(guest,replacement.token(),true,now+2)==null,"aceite não pode repetir");
                need(book.remove(unrelatedA,untouched.token(),false,now)==untouched,"limpeza da fixture");
            }
        }
    }

    public static void main(String[] args) {
        checkLifecycle();
        need(DuoInvites.cancelRequired(false, false, true, true, 10, 20),
                "participante ausente");
        need(DuoInvites.cancelRequired(true, true, false, false, 10, 20),
                "contraparte ausente");
        need(DuoInvites.cancelRequired(true, false, true, true, 10, 20),
                "participante desconectado ou indisponível");
        need(DuoInvites.cancelRequired(true, true, true, false, 10, 20),
                "contraparte em rodada ativa ou indisponível");
        need(DuoInvites.cancelRequired(true, true, true, true, 20, 20),
                "convite expirado no limite");
        need(!DuoInvites.cancelRequired(true, true, true, true, 19, 20),
                "convite válido entre participantes disponíveis");
        System.out.println("Convites: predicado e ciclo do livro (host/convidado, cancelamento bilateral, reconexão e token antigo), sem clientes Minecraft.");
    }
}
