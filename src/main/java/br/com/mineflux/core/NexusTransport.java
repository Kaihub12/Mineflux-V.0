package br.com.mineflux.core;

/** Talha de translação sob a viga real de recebimento do Mercado. Somente visual. */
public final class NexusTransport {
    // Coordenadas locais do renderer: o centro de cada bloco horizontal está em (x + .5, z + .5).
    public static final int CENTER_X = NexusPlan.MARKET_X;
    public static final int CENTER_Z = NexusPlan.MARKET_Z - 13;
    // Mantém a caçamba dentro das duas linhas de blocos do vão (z35..36).
    private static final double RAIL_Z = CENTER_Z + .125;
    // Envoltória conservadora, na mesma origem local de draw; inclui o percurso completo.
    public static final double MIN_X = CENTER_X - 6.5, MAX_X = CENTER_X + 6.5;
    public static final double MIN_Y = 6.3, MAX_Y = 9.05;
    public static final double MIN_Z = RAIL_Z - .65, MAX_Z = RAIL_Z + .65;
    private static final int GRAPHITE = 0x393c40, STEEL = 0x596263, IRON = 0x737e79,
            COPPER = 0x926949, PATINA = 0x526e66, ORE = 0x817367;

    private static void part(Foundry.Boxes b, double u, double h, double v,
                             double w, double height, double depth, int color) {
        b.box(CENTER_X + u, h, RAIL_Z + v, w, height, depth, 0, color);
    }

    public static void draw(Foundry.Boxes b, double tick) {
        // O pórtico físico do cais já tem pilares até o chão e uma travessa entre x35 e x51.
        // As três sapatas tocam a face inferior dessa travessa (F+9), sem postes atravessáveis.
        for (int u = -5; u <= 5; u += 5) {
            part(b, u, 8.945, 0, .71, .11, .62, STEEL);
            part(b, u, 8.78, 0, .32, .24, .34, GRAPHITE);
        }
        // Perfil I contínuo. As rodas abraçam o banzo inferior em vez de flutuar sobre a caçamba.
        part(b, 0, 8.66, 0, 12.85, .13, .53, IRON);
        part(b, 0, 8.48, 0, 12.85, .32, .16, GRAPHITE);
        part(b, 0, 8.30, 0, 12.85, .12, .47, STEEL);
        for (int side = -1; side <= 1; side += 2)
            part(b, side * 6.22, 8.31, 0, .22, .42, .53, COPPER);

        // Uma única talha, sem letreiros/setas, janelas de trem ou lampejos.
        // A mudança de direção tem velocidade nula nos extremos. tick=0 também é pose estática válida.
        double x = 4.8 * Math.cos(tick * (2 * Math.PI / 480));
        for (int face = -1; face <= 1; face += 2) {
            for (int axle = -1; axle <= 1; axle += 2) {
                part(b, x + axle * .38, 8.46, face * .17, .22, .22, .13, GRAPHITE);
                part(b, x + axle * .38, 8.29, face * .275, .15, .44, .09, STEEL);
            }
            part(b, x, 8.07, face * .27, 1.05, .16, .11, IRON);
        }
        part(b, x, 8.01, 0, .91, .2, .65, GRAPHITE);
        part(b, x, 7.88, 0, .57, .19, .45, PATINA);
        // Dois tirantes saem da travessa da talha e terminam nas chapas da boca da caçamba.
        part(b, x, 7.74, 0, 1.60, .13, .26, STEEL);
        for (int side = -1; side <= 1; side += 2)
            part(b, x + side * .73, 7.36, 0, .11, .74, .13, GRAPHITE);

        // Caçamba escalonada de chapa escura, minério visível e duas cintas de cobre gasto.
        part(b, x, 6.43, 0, 1.59, .18, .83, GRAPHITE);
        part(b, x, 6.62, 0, 1.82, .28, .99, STEEL);
        part(b, x, 6.84, 0, 2.03, .30, 1.11, IRON);
        for (int end = -1; end <= 1; end += 2)
            part(b, x + end * .965, 7.00, 0, .13, .20, 1.19, GRAPHITE);
        for (int face = -1; face <= 1; face += 2) {
            part(b, x, 7.00, face * .54, 2.05, .15, .11, GRAPHITE);
            for (int strap = -1; strap <= 1; strap += 2)
                part(b, x + strap * .64, 6.77, face * .54, .14, .41, .06, COPPER);
        }
        part(b, x - .50, 7.00, -.04, .48, .25, .52, ORE);
        part(b, x + .03, 7.05, .04, .62, .30, .55, STEEL);
        part(b, x + .56, 7.01, -.10, .47, .21, .56, ORE);
    }

    private NexusTransport() {}
}
