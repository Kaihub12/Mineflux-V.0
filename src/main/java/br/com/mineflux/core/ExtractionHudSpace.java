package br.com.mineflux.core;

/** Espaço lógico já escalado do HUD; sem dependência gráfica para testar GUIs estreitas. */
public final class ExtractionHudSpace {
    public record Fit(int width,int rowCount) {}
    private ExtractionHudSpace(){}

    /** Margens de 6 px até a coluna direita e de 5 px acima/abaixo do texto. */
    public static Fit fit(int x,int y,int rightColumn,int safeBottom,int rowHeight){
        if(rowHeight<=0)return new Fit(0,0);
        int width=Math.min(206,rightColumn-x-6);
        int rows=Math.min(7,Math.max(0,safeBottom-y-10)/rowHeight);
        return width<100||rows<1?new Fit(0,0):new Fit(width,rows);
    }
}
