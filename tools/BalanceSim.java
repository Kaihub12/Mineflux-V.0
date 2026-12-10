import br.com.mineflux.core.*;

/** Simulação grosseira de ritmo de progressão (0.10.8). Modelo, não medição: valide em jogo. */
public class BalanceSim {
    // minério por minuto a velocidade total 1.0 (ajustável); mina por nível (ProgressionCatalog.requiredLevelMine)
    static double unitsPerMinute(double speed) { return 45.0 * speed; }

    public static void main(String[] args) {
        double[] oldScale = {1.0};
        System.out.println("nivel | horas (novo) | XP/unid | XP acumulado");
        long totalXp = 0; double minutes = 0; int level = 1;
        int[] marks = {5, 10, 12, 18, 20, 30, 40, 50, 60};
        int mi = 0;
        while (level < 60) {
            long need = ProgressionCatalog.experienceForNextLevel(level);
            int mine = 0;
            for (int m = 7; m >= 0; m--) if (level >= ProgressionCatalog.requiredLevelMine(m)) { mine = m; break; }
            // velocidade total modelada: cresce de 0.6 (serviço) a ~2.0 (endgame) com o nível
            double speed = 0.6 + 1.4 * Math.min(1.0, level / 45.0);
            double xpPerMin = unitsPerMinute(speed) * Balance.xpPerUnit(mine);
            minutes += need / xpPerMin; totalXp += need; level++;
            if (mi < marks.length && level == marks[mi]) {
                System.out.printf("%5d | %12.1f | %7d | %d%n", level, minutes / 60.0, Balance.xpPerUnit(mine), totalXp);
                mi++;
            }
        }
    }
}
