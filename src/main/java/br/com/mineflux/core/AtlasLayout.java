package br.com.mineflux.core;

/** Logical pixels in the map panel; provide a text-only page instead of an unreadable thumbnail. */
public record AtlasLayout(int chartSize,int textOffset,int pageSize) {
    public static AtlasLayout fit(int textWidth,int bodyHeight) {
        int size=Math.min(128,Math.min(bodyHeight-2,textWidth-132));
        if(size<56)size=0;
        return new AtlasLayout(size,size==0?0:size+8,Math.max(1,bodyHeight/GuideLayout.LINE_HEIGHT));
    }
}
