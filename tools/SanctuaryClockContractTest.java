import java.nio.file.*;
/** Production-clock wiring regression. Numerical edge cases are in SanctuaryVariantsTest. */
public final class SanctuaryClockContractTest {
    public static void main(String[] args)throws Exception{
        var dir=Path.of("src/main/java/br/com/mineflux/mine");
        String cast=Files.readString(dir.resolve("GemMasteryService.java")).replaceAll("\\s+","");
        String controller=Files.readString(dir.resolve("MineManager.java")).replaceAll("\\s+","");
        if(!controller.contains("longnow=player.serverLevel().getGameTime();")
                ||!controller.contains("powers.readiness(slot,now,")
                ||!controller.contains("powers.spend(slot,now,"))
            throw new AssertionError("Original cooldown time domain changed; review Sanctuary TIME contract.");
        if(!cast.contains("sustainCooldown(slot,p.serverLevel().getGameTime(),rank)")
                ||cast.contains("sustainCooldown(slot,p.tickCount,rank)"))
            throw new AssertionError("Sanctuary cooldown acceleration must use the same dimension game clock, not player age.");
        System.out.println("SanctuaryClockContract: actual cast and spending use level game-time; no player tickCount");
    }
}
