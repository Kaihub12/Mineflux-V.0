package br.com.mineflux.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.text.DecimalFormatSymbols;

/** Preferência da instalação cliente; não vem de options.txt, mundo ou servidor. */
public enum InterfaceLanguage {
    PT_BR("pt_br", Locale.forLanguageTag("pt-BR")), EN_US("en_us", Locale.US);

    public final String code;
    public final Locale locale;
    InterfaceLanguage(String code, Locale locale) { this.code = code; this.locale = locale; }
    public InterfaceLanguage other() { return this == PT_BR ? EN_US : PT_BR; }

    public static InterfaceLanguage read(Path file) throws IOException {
        if (!Files.isRegularFile(file) || Files.size(file) > 64) return PT_BR;
        return EN_US.code.equals(Files.readString(file, StandardCharsets.UTF_8).strip()) ? EN_US : PT_BR;
    }
    public void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "mineflux-language-", ".tmp");
        try {
            Files.writeString(temp, code + "\n", StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(temp); }
    }
    /** Só altera o separador decimal da abreviação neutra. O núcleo econômico permanece intacto. */
    public static String shortValue(double value, Locale locale) {
        return Economy.abbreviated(value).replace('.', DecimalFormatSymbols.getInstance(locale).getDecimalSeparator());
    }

    /** Chaves do próprio MineFlux, inclusive a categoria especial de atalhos. */
    public static boolean owns(String key) {
        return key.startsWith("mineflux.") || key.contains(".mineflux.") || key.equals("key.categories.mineflux");
    }
}
