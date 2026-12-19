package br.com.mineflux.core;

/** Microgestos e limites de feedback. Só apresentação; não altera ações nem recompensa. */
public final class NexusWorkbeat {
    /** Um gesto breve por ciclo com entrada e saída suaves e repouso real entre gestos. */
    public static float gesture(double ticks, HubLayout.Role role) {
        double duration = 38 + role.ordinal() * 2;
        double period = 210 + role.ordinal() * 17;
        double offset = ticks + role.ordinal() * 71;
        double phase = offset - period * Math.floor(offset / period);
        if (phase >= duration) return 0;
        double sine = Math.sin(Math.PI * phase / duration);
        return (float)(sine * sine);
    }

    /** Dois pontos de luz descrevem voos curtos à altura dos olhos, com pausas escuras.
     * Reutiliza o orçamento de partículas do jardim; não cria criaturas nem rastros de display. */
    public static NexusMotion.Pose glow(long tick,int intensity,double distSquared) {
        if(intensity<=0 || distSquared>14*14) return null;
        int stride=intensity==1?24:intensity==2?12:8;
        if(Math.floorMod(tick,stride)!=0) return null;
        int phase=(int)Math.floorMod(tick,240L);
        if(phase>=144) return null;
        boolean left=phase<72;
        double u=(phase%72)/72.0;
        var t=NexusMotion.AMBER_SEED;
        return new NexusMotion.Pose(t.x()+(left?-3.4:4.0)+Math.sin(u*2.5)*1.1,
                HubLayout.FLOOR+2.3+Math.sin(u*3.6)*.38,
                t.z()+3.9+(left?1:-1)*Math.sin(u*2.9)*.9);
    }

    /** Só o flanco de subida. Se as estações tocarem juntas há um único acento. */
    public static final class DeviceEdges {
        private long previous;
        public int update(long active) {
            long first = active & ~previous;
            previous = active;
            return first == 0 ? -1 : Long.numberOfTrailingZeros(first);
        }
    }

    /** Uma resposta à chegada, nunca um som que toca em loop enquanto se fica parado.
     * Histerese espacial e intervalo mínimo global evitam repetição na fronteira. */
    public static final class Approach {
        private boolean inside;
        private long entered, last;
        private boolean played, heard;
        public boolean update(long tick, double distSquared) {
            if (distSquared >= 18*18) { inside = false; played = false; return false; }
            if (!inside && distSquared <= 10*10) { inside = true; entered = tick; }
            if (!inside || played || tick-entered < 20 || (heard && tick-last < 600)) return false;
            played = true; heard = true; last = tick; return true;
        }
    }

    private NexusWorkbeat() {}
}
