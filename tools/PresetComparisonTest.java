import br.com.mineflux.core.*;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A comparação tem o mesmo resultado de aplicar em memória, sem gravar ou debitar. */
public final class PresetComparisonTest {
    private static final Gear GEAR=Gear.INDUSTRIAL;
    private static final ProgressionData PROGRESSION=ProgressionData.EMPTY;
    private static final String SPEED=FluxCard.SPEED.id();
    private static int checks;
    private static void check(boolean pass,String note){checks++;if(!pass)throw new AssertionError(note);}
    private static PresetComparison.Preview preview(GearLoadout gear,CardAlbum album){
        return PresetComparison.preview(0,gear,album,PROGRESSION,album.slots(),Map.of(GEAR.id,100L),g->true);
    }
    private static PresetComparison.Delta find(PresetComparison.Preview preview,BuildComparison.Metric metric){
        return preview.changes().stream().filter(change->change.metric()==metric).findFirst().orElseThrow();
    }
    private static FluxBuilds slot(FluxBuilds.FluxBuild build){return new FluxBuilds(List.of(build),0);}
    public static void main(String[] args){
        Arsenal unlocked=Arsenal.EMPTY.unlock(ToolModule.OVERCLOCK_CORE).unlock(ToolModule.VALUE_CORE)
                .unlock(ToolModule.WIDE_HEAD).unlock(ToolModule.CAPACITOR_SOCKET);
        GearLoadout current=new GearLoadout(GEAR.id,Map.of(GEAR.id,2),unlocked.install(GEAR,ToolModule.OVERCLOCK_CORE));
        Arsenal next=unlocked.install(GEAR,ToolModule.VALUE_CORE).install(GEAR,ToolModule.WIDE_HEAD)
                .install(GEAR,ToolModule.CAPACITOR_SOCKET);
        var target=current.withArsenal(next);
        CardAlbum owned=new CardAlbum(Map.of(SPEED,2),Map.of(SPEED,3),List.of(),3,0,0,
                List.of(),FluxBuilds.EMPTY,List.of(SPEED));
        var build=FluxBuilds.EMPTY.save(0,target,owned,0);
        var album=owned.withBuilds(build);
        var report=preview(current,album);
        check(report.ready() && report.modules().equals(next.equipped(GEAR)),"mostra os módulos reais do resultado");
        check(find(report,BuildComparison.Metric.SPEED).after()<find(report,BuildComparison.Metric.SPEED).before(),
                "a troca de Núcleo pode perder velocidade");
        check(find(report,BuildComparison.Metric.SALE_MULTIPLIER).after()>find(report,BuildComparison.Metric.SALE_MULTIPLIER).before(),
                "a troca de Núcleo pode aumentar a venda");
        check(find(report,BuildComparison.Metric.AREA_TARGETS).after()==3,"Varredura usa faixa de três alvos");
        check(find(report,BuildComparison.Metric.COOLDOWN_REDUCTION).after()==.10,"Capacitor usa a recarga real");
        check(current.arsenal().equipped(GEAR).core().equals(ToolModule.OVERCLOCK_CORE.id)
                && album.builds()==build && album.deck().isEmpty() && album.nextShadow()==FluxCard.SPEED,
                "prévia não instalou, editou deck nem consumiu Sombra");
        var applied=album.builds().apply(0,current,album,3,build.revision());
        check(applied!=null && applied.gear().arsenal().equipped(GEAR).equals(report.modules()),
                "módulos coincidem com apply em memória");
        var legacy=owned.withBuilds(slot(new FluxBuilds.FluxBuild(true,GEAR.id,List.of())));
        var legacyReport=preview(current,legacy);
        check(legacyReport.ready() && legacyReport.modules().equals(current.arsenal().equipped(GEAR))
                && legacyReport.changes().isEmpty(),"preset legado mantém instalações da ferramenta de destino");
        check(preview(current,owned)==null,"slot vazio não fabrica benefíco");
        check(PresetComparison.preview(0,current,album,PROGRESSION,3,Map.of(GEAR.id,100L),g->false).status()==PresetComparison.Status.LOCKED,
                "prévia bloqueia a arma se o requisito real não for cumprido");
        var explicitClear=owned.withBuilds(slot(new FluxBuilds.FluxBuild(true,GEAR.id,List.of(),
                Optional.of(new FluxBuilds.ModuleSnapshot("","","")))));
        check(preview(current,explicitClear).modules().empty() && !current.arsenal().equipped(GEAR).empty(),
                "snapshot explicitamente vazio limpa só a prévia");
        var wrong=owned.withBuilds(slot(new FluxBuilds.FluxBuild(true,GEAR.id,List.of(),
                Optional.of(new FluxBuilds.ModuleSnapshot("",ToolModule.WIDE_HEAD.id,"")))));
        check(preview(current,wrong).status()==PresetComparison.Status.INVALID,"módulo no encaixe errado é rejeitado");
        var lacking=current.withArsenal(Arsenal.EMPTY.unlock(ToolModule.OVERCLOCK_CORE).install(GEAR,ToolModule.OVERCLOCK_CORE));
        check(preview(lacking,album).status()==PresetComparison.Status.INVALID,"não libera esquema faltante");
        var deck=owned.withBuilds(slot(new FluxBuilds.FluxBuild(true,GEAR.id,List.of(SPEED,SPEED))));
        check(PresetComparison.preview(0,current,deck,PROGRESSION,1,Map.of(GEAR.id,100L),g->true).status()==PresetComparison.Status.INVALID,
                "limite atualizado de deck é respeitado");
        check(preview(current,deck).changes().isEmpty(),"Sombra não concede bônus passivo à expedição seguinte");
        check(owned.nextShadow()==FluxCard.SPEED && owned.owned(FluxCard.SPEED)==2,"prever não usa cartas");
        System.out.println("Prévias de preset: "+checks+" verificações de ganho, perda, slots, Sombra e compatibilidade.");
    }
}
