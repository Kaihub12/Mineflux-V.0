package br.com.mineflux.core;

/** Pulso de presença reutilizável, sem dependências do cliente. Altura axial normalizada (0–1). */
public final class RiftPulse {
    // A praça mudou, não a largura da faixa de atenuação nem a intensidade dos perfis.
    public static final double FADE_RADIUS = Math.max(24,Math.hypot(HubLayout.SPAWN.x(),HubLayout.SPAWN.z()));
    public static final double END_RADIUS = FADE_RADIUS + 10;
    private static final double START_RADIUS = FADE_RADIUS + 3;
    private static final double START_HEIGHT = 11, END_HEIGHT = 19;
    public static final int PERIOD = 120;

    private static double smooth(double start, double end, double value) {
        double u = Math.max(0, Math.min(1, (value-start)/(end-start)));
        return u*u*(3-2*u);
    }

    public static double influence(double radialSquared, double aboveFloor, int intensity, boolean motion) {
        if (!motion || intensity <= 0 || radialSquared >= END_RADIUS*END_RADIUS) return 0;
        double height = Math.abs(aboveFloor-2);
        double profile = intensity == 1 ? .44 : intensity == 2 ? .78 : 1;
        return profile*(1-smooth(FADE_RADIUS,END_RADIUS,Math.sqrt(radialSquared)))
                *(1-smooth(START_HEIGHT,END_HEIGHT,height));
    }

    /** Carrega nas bordas, atravessa a fissura de baixo para cima e apaga em repouso. */
    public static double sample(double tick, double axialHeight) {
        double t = tick-Math.floor(tick/PERIOD)*PERIOD;
        double h = Math.max(0,Math.min(1,axialHeight));
        double windup = .26*smooth(3,23,t)*(1-smooth(23,42,t));
        double head = smooth(25,63,t);
        double crest = .88*smooth(24,33,t)*(1-smooth(60,73,t))
                *(1-smooth(.05,.37,Math.abs(h-head)));
        double cooling = .24*smooth(57,66,t)*(1-smooth(66,98,t))*(.44+.56*h);
        return Math.min(1,windup+crest+cooling);
    }

    /** Relógio local: rearma fora do alcance, mas não ao cruzar a borda interna. */
    public static final class Arrival {
        private long start = Long.MIN_VALUE;
        private long last = Long.MIN_VALUE;
        private boolean nearby;

        public void reset() {
            start = last = Long.MIN_VALUE;
            nearby = false;
        }

        public void update(long now, double radialSquared, double aboveFloor, int intensity, boolean motion) {
            if (now < last) reset();
            last = now;
            if (influence(radialSquared,aboveFloor,intensity,motion)==0) {
                nearby = false;
                start = Long.MIN_VALUE;
            } else if (!nearby && radialSquared <= START_RADIUS*START_RADIUS
                    && Math.abs(aboveFloor-2) <= START_HEIGHT) {
                nearby = true;
                start = now;
            }
        }

        public double phase(long now, double fraction) {
            if (!nearby || now < start) return 0;
            return (now-start)%PERIOD+fraction;
        }
    }

    private RiftPulse(){}
}
