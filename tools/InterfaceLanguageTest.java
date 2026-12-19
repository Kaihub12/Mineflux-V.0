import br.com.mineflux.core.InterfaceLanguage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Comparator;

public final class InterfaceLanguageTest {
    private static int n = 0;
    private static void ok(boolean condition) { if (!condition) throw new AssertionError("passo " + (n+1)); ++n; }
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("mineflux-locale-test");
        try {
            Path a = dir.resolve("instancia-a/config/mineflux-language.txt");
            Path b = dir.resolve("instancia-b/config/mineflux-language.txt");
            var vanillaLocale = Locale.getDefault();
            ok(InterfaceLanguage.read(a) == InterfaceLanguage.PT_BR);
            ok(!Files.exists(a.getParent())); // defaults não tocam na instalação
            ok(InterfaceLanguage.PT_BR.other() == InterfaceLanguage.EN_US);
            InterfaceLanguage.EN_US.write(a);
            ok(InterfaceLanguage.read(a) == InterfaceLanguage.EN_US);
            ok(InterfaceLanguage.read(b) == InterfaceLanguage.PT_BR);
            ok(InterfaceLanguage.EN_US.other() == InterfaceLanguage.PT_BR);
            InterfaceLanguage.PT_BR.write(a);
            ok(InterfaceLanguage.read(a) == InterfaceLanguage.PT_BR);
            ok(Files.readString(a).strip().equals("pt_br"));
            ok(NumberFormat.getIntegerInstance(InterfaceLanguage.PT_BR.locale).format(1500).equals("1.500"));
            ok(NumberFormat.getIntegerInstance(InterfaceLanguage.EN_US.locale).format(1500).equals("1,500"));
            ok(InterfaceLanguage.shortValue(1250, InterfaceLanguage.PT_BR.locale).equals("1,25K"));
            ok(InterfaceLanguage.shortValue(1250, InterfaceLanguage.EN_US.locale).equals("1.25K"));
            ok(InterfaceLanguage.shortValue(1e100, InterfaceLanguage.PT_BR.locale).equals("1,00e+100"));
            ok(Locale.getDefault().equals(vanillaLocale));
            for (String key : List.of("gui.mineflux.done","block.mineflux.ore","key.categories.mineflux","msg.mineflux.return","mineflux.example"))
                ok(InterfaceLanguage.owns(key));
            for (String key : List.of("gui.done","key.categories.movement","gui.othermod.key","key.categories.mineflux2","block.minecraft.stone"))
                ok(!InterfaceLanguage.owns(key));
            for (String invalid : List.of("", "fr_fr", "en_us".repeat(20))) {
                Files.writeString(a, invalid);
                ok(InterfaceLanguage.read(a) == InterfaceLanguage.PT_BR);
            }
            try (var children = Files.list(a.getParent())) { ok(children.count() == 1); }
        } finally {
            try (var walk = Files.walk(dir)) {
                for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
        System.out.println("InterfaceLanguageTest: " + n + " verificações");
    }
}
