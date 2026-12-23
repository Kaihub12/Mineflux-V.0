package br.com.mineflux.client.guardian;
// Generated from tools/guardian_visual_052.py. Rigs are measured in model units.
public final class GuardianGeometry {
    private GuardianGeometry() {}
    public static final int ATLAS=128;
    public static final String[] NAMES={"power","space","reality","soul","time","mind"};
    public record Box(int u,int v,int x,int y,int z,int w,int h,int d,int material) {}
    public record Part(String name,int x,int y,int z,Box[] boxes) {}
    public static Part[] parts(int gem) { return DATA[gem>=0&&gem<DATA.length?gem:0]; }
    private static final Part[][] DATA={
        new Part[]{ // power
            new Part("feet",0,22,0,new Box[]{
                new Box(1,40,-6,-1,-4,5,3,8,0),
                new Box(29,40,1,-1,-4,5,3,8,0),
                new Box(47,53,-5,-2,-4,3,2,5,2),
                new Box(65,53,2,-2,-4,3,2,5,2),
            }),
            new Part("legs",0,16,0,new Box[]{
                new Box(53,25,-6,-1,-3,5,6,6,1),
                new Box(77,25,1,-1,-3,5,6,6,1),
                new Box(101,63,-5,1,-4,3,3,1,3),
                new Box(111,63,2,1,-4,3,3,1,3),
                new Box(77,40,-4,-4,-3,8,3,6,2),
            }),
            new Part("body",0,5,0,new Box[]{
                new Box(1,1,-5,-10,-2,10,17,5,0),
                new Box(17,63,-4,-11,-4,8,4,1,1),
                new Box(83,53,-3,-7,-4,6,5,1,3),
                new Box(73,63,-3,-1,-4,6,3,1,2),
                new Box(77,1,-2,-10,3,4,15,1,2),
                new Box(19,53,-4,5,-2,8,2,5,1),
            }),
            new Part("head",0,-10,0,new Box[]{
                new Box(25,25,-3,-4,-4,6,5,7,0),
                new Box(37,63,-2,-5,-2,4,1,4,1),
                new Box(1,71,-3,-3,-5,6,2,1,2),
                new Box(17,71,-2,-3,-6,4,1,1,3),
            }),
            new Part("left",3,-3,0,new Box[]{
                new Box(33,1,0,-10,-3,4,12,6,1),
                new Box(107,40,0,-13,-2,3,3,5,0),
                new Box(101,25,1,2,-3,3,5,6,0),
                new Box(89,1,0,7,-4,4,6,7,2),
                new Box(113,1,1,7,-5,3,4,1,3),
                new Box(29,71,1,11,-5,3,1,1,3),
                new Box(99,53,2,-11,-3,2,1,5,2),
            }),
            new Part("right",-3,-3,0,new Box[]{
                new Box(55,1,-4,-10,-3,4,12,6,1),
                new Box(1,53,-3,-13,-2,3,3,5,0),
                new Box(57,40,-4,2,-3,3,5,6,0),
                new Box(1,25,-4,7,-4,4,6,7,2),
                new Box(115,53,-4,7,-5,3,4,1,3),
                new Box(39,71,-4,11,-5,3,1,1,3),
                new Box(1,63,-4,-11,-3,2,1,5,2),
            }),
            new Part("crest",0,-5,3,new Box[]{
                new Box(55,63,-3,-3,0,6,3,2,1),
                new Box(89,63,-2,-6,1,4,3,1,3),
            }),
        },
        new Part[]{ // space
            new Part("feet",0,22,0,new Box[]{
                new Box(69,1,-6,-1,-4,4,3,8,0),
                new Box(95,1,2,-1,-4,4,3,8,0),
            }),
            new Part("legs",0,12,0,new Box[]{
                new Box(37,1,-5,0,-2,3,10,4,1),
                new Box(53,1,2,0,-2,3,10,4,1),
                new Box(87,35,-4,3,-3,2,5,1,3),
                new Box(95,35,2,3,-3,2,5,1,3),
            }),
            new Part("base",0,9,0,new Box[]{
                new Box(1,23,-6,-2,-3,12,4,6,0),
                new Box(99,23,-4,-4,-2,8,2,4,1),
                new Box(113,35,-2,-2,-4,4,2,1,3),
            }),
            new Part("left",4,4,0,new Box[]{
                new Box(1,1,0,-14,-3,2,14,6,1),
                new Box(39,23,-2,-17,-3,4,3,6,0),
                new Box(83,23,0,-11,-4,2,7,1,3),
                new Box(35,35,-4,-11,-2,4,2,4,2),
            }),
            new Part("right",-4,4,0,new Box[]{
                new Box(19,1,-2,-14,-3,2,14,6,1),
                new Box(61,23,-2,-17,-3,4,3,6,0),
                new Box(91,23,-2,-11,-4,2,7,1,3),
                new Box(53,35,0,-11,-2,4,2,4,2),
            }),
            new Part("crown",0,-13,0,new Box[]{
                new Box(1,35,-6,-3,-2,12,3,4,0),
                new Box(1,44,-4,-4,-2,8,1,4,2),
                new Box(45,44,-3,-2,-3,6,1,1,3),
            }),
            new Part("heart",0,1,2,new Box[]{
                new Box(103,35,-1,-7,-2,2,3,2,3),
                new Box(71,35,-2,-4,-2,4,3,3,2),
                new Box(27,44,-1,-1,-2,2,1,2,3),
                new Box(37,44,-1,-3,-3,2,2,1,3),
            }),
        },
        new Part[]{ // reality
            new Part("feet",0,22,0,new Box[]{
                new Box(61,1,-6,-1,-4,12,3,8,0),
                new Box(33,30,-5,-3,-3,10,2,6,2),
            }),
            new Part("legs",0,12,0,new Box[]{
                new Box(21,1,-2,-1,-3,4,8,6,1),
                new Box(31,42,-4,5,-2,8,2,4,0),
                new Box(1,42,-5,7,-2,10,2,4,1),
                new Box(119,1,-1,1,-4,2,3,1,3),
            }),
            new Part("spine",0,0,0,new Box[]{
                new Box(1,1,-2,-10,-2,4,22,5,0),
                new Box(43,1,-1,-7,3,2,13,1,2),
                new Box(51,1,-1,-6,-5,2,11,2,3),
                new Box(49,50,-1,7,-3,2,3,1,2),
            }),
            new Part("left",2,-6,-1,new Box[]{
                new Box(103,1,-1,-6,-3,4,8,3,1),
                new Box(57,42,1,-9,-1,3,3,3,0),
                new Box(85,30,-1,2,-3,4,5,3,0),
                new Box(71,42,0,7,-2,3,3,3,2),
                new Box(73,50,0,-4,-4,3,1,1,3),
                new Box(83,50,0,2,-4,3,1,1,3),
            }),
            new Part("right",-2,-1,-1,new Box[]{
                new Box(1,30,-3,-6,-3,4,7,3,1),
                new Box(85,42,-4,-8,-1,3,2,3,0),
                new Box(17,30,-3,1,-3,4,6,3,0),
                new Box(101,30,-2,7,-2,3,5,3,2),
                new Box(93,50,-3,-4,-4,3,1,1,3),
                new Box(103,50,-3,4,-4,3,1,1,3),
            }),
            new Part("press",0,7,-3,new Box[]{
                new Box(1,50,-5,-1,-1,10,2,2,2),
                new Box(27,50,-4,1,-1,8,2,2,3),
                new Box(57,50,-3,3,-1,6,1,1,2),
            }),
            new Part("head",0,-11,0,new Box[]{
                new Box(67,30,-2,-4,-2,4,4,4,2),
                new Box(111,42,-1,-6,-1,2,2,2,3),
                new Box(99,42,-4,-3,1,2,2,3,0),
                new Box(115,30,2,-4,1,2,3,3,0),
            }),
        },
        new Part[]{ // soul
            new Part("feet",0,22,0,new Box[]{
                new Box(13,22,-2,-1,-5,4,3,4,2),
                new Box(31,22,-6,-1,1,4,3,4,0),
                new Box(49,22,2,-1,1,4,3,4,0),
            }),
            new Part("legs",0,10,0,new Box[]{
                new Box(13,1,-1,1,-4,2,10,3,0),
                new Box(65,1,-4,4,1,2,7,3,0),
                new Box(77,1,2,4,1,2,7,3,0),
                new Box(89,1,-3,1,-2,6,3,5,1),
                new Box(49,32,-4,6,0,8,2,3,2),
            }),
            new Part("spine",0,1,1,new Box[]{
                new Box(1,1,-1,-5,-1,2,16,3,0),
                new Box(1,32,-2,7,-2,4,2,4,1),
                new Box(89,32,-4,-5,-1,3,2,3,2),
                new Box(103,32,1,-5,-1,3,2,3,2),
                new Box(99,22,-5,-10,-1,2,5,2,1),
                new Box(109,22,3,-10,-1,2,5,2,1),
                new Box(19,32,-4,-14,-1,2,4,2,0),
                new Box(29,32,2,-14,-1,2,4,2,0),
            }),
            new Part("left",3,-9,0,new Box[]{
                new Box(67,22,-1,-3,-2,3,3,4,1),
                new Box(113,1,0,0,-1,2,5,3,0),
                new Box(25,1,-1,5,-3,4,5,5,2),
                new Box(119,22,0,6,-4,2,3,1,3),
                new Box(1,40,0,10,-2,2,2,3,0),
            }),
            new Part("right",-3,-3,0,new Box[]{
                new Box(83,22,-2,-3,-2,3,3,4,1),
                new Box(1,22,-2,0,-1,2,5,3,0),
                new Box(45,1,-3,5,-3,4,5,5,2),
                new Box(25,40,-2,6,-4,2,3,1,3),
                new Box(13,40,-2,10,-2,2,2,3,0),
            }),
            new Part("head",0,-12,1,new Box[]{
                new Box(73,32,-2,-2,-1,4,2,3,2),
                new Box(117,32,-1,-5,-1,2,3,2,3),
                new Box(33,40,-3,-3,0,1,3,1,1),
                new Box(39,40,2,-3,0,1,3,1,1),
            }),
            new Part("heart",0,-3,-1,new Box[]{
                new Box(39,32,-1,-2,-1,2,4,2,2),
                new Box(45,40,-1,-1,-2,2,2,1,3),
            }),
        },
        new Part[]{ // time
            new Part("feet",0,22,0,new Box[]{
                new Box(43,19,-5,-1,-4,4,3,8,0),
                new Box(69,19,1,-1,-4,4,3,8,0),
            }),
            new Part("legs",0,12,0,new Box[]{
                new Box(29,1,-4,0,-2,3,10,4,1),
                new Box(45,1,1,0,-2,3,10,4,1),
            }),
            new Part("lower",0,12,0,new Box[]{
                new Box(71,1,-6,-2,-4,12,4,8,0),
                new Box(1,43,-4,-4,-2,8,2,4,2),
                new Box(97,43,-3,0,-5,6,1,1,3),
            }),
            new Part("left",4,0,0,new Box[]{
                new Box(1,1,0,-6,-2,2,12,4,1),
                new Box(103,19,-1,-9,-3,3,3,6,0),
                new Box(31,32,-1,6,-3,3,3,6,0),
                new Box(113,1,0,-5,-3,2,9,1,2),
            }),
            new Part("right",-4,0,0,new Box[]{
                new Box(15,1,-2,-6,-2,2,12,4,1),
                new Box(51,32,-2,-9,-3,3,3,6,0),
                new Box(71,32,-2,6,-3,3,3,6,0),
                new Box(95,19,-2,-5,-3,2,9,1,2),
            }),
            new Part("crown",0,-12,0,new Box[]{
                new Box(1,19,-6,0,-4,12,3,8,0),
                new Box(1,32,-4,-3,-3,8,3,6,2),
                new Box(27,43,-2,-5,-2,4,2,4,1),
                new Box(61,43,-3,0,-5,6,2,1,3),
            }),
            new Part("pendulum",0,-9,-1,new Box[]{
                new Box(61,1,-1,0,-1,2,12,2,1),
                new Box(91,32,-3,10,-2,6,4,4,2),
                new Box(77,43,-2,11,-3,4,2,1,3),
                new Box(113,32,-1,13,-1,2,2,2,0),
            }),
            new Part("seal",0,6,-4,new Box[]{
                new Box(45,43,-3,-2,0,6,4,1,1),
                new Box(89,43,-1,-1,-1,2,2,1,3),
            }),
        },
        new Part[]{ // mind
            new Part("feet",0,22,0,new Box[]{
                new Box(47,32,-2,-1,-4,4,3,3,0),
                new Box(59,22,-5,-1,0,3,3,4,0),
                new Box(75,22,2,-1,0,3,3,4,0),
            }),
            new Part("legs",0,11,0,new Box[]{
                new Box(21,1,-1,2,-3,2,9,3,1),
                new Box(67,1,-3,5,1,2,6,3,1),
                new Box(79,1,1,5,1,2,6,3,1),
                new Box(91,1,-4,0,-2,8,3,5,0),
                new Box(1,22,-2,-2,-3,4,2,6,2),
            }),
            new Part("body",0,2,0,new Box[]{
                new Box(1,1,-2,-5,-2,4,14,5,0),
                new Box(119,1,-1,-6,-3,2,5,1,2),
                new Box(111,32,-1,-5,-4,2,3,1,3),
            }),
            new Part("left",3,-1,0,new Box[]{
                new Box(23,22,-1,-3,-2,4,4,4,1),
                new Box(91,22,1,1,-1,2,4,3,0),
                new Box(63,32,0,5,-3,3,2,4,2),
                new Box(115,22,1,7,-2,1,3,2,3),
            }),
            new Part("right",-3,-1,0,new Box[]{
                new Box(41,22,-3,-3,-2,4,4,4,1),
                new Box(103,22,-3,1,-1,2,4,3,0),
                new Box(79,32,-3,5,-3,3,2,4,2),
                new Box(95,32,-2,7,-2,1,3,2,3),
            }),
            new Part("head",0,-6,0,new Box[]{
                new Box(1,32,-5,-3,-1,10,3,3,1),
                new Box(29,32,-3,-2,-3,6,4,2,2),
                new Box(9,40,-1,-1,-4,2,2,1,3),
            }),
            new Part("visorLeft",4,-9,0,new Box[]{
                new Box(33,1,0,-7,-1,2,7,3,2),
                new Box(119,32,0,-5,-2,2,3,1,3),
                new Box(17,40,0,-8,0,2,1,1,0),
            }),
            new Part("visorRight",-4,-9,0,new Box[]{
                new Box(45,1,-2,-7,-1,2,7,3,2),
                new Box(1,40,-2,-5,-2,2,3,1,3),
                new Box(25,40,-2,-8,0,2,1,1,0),
            }),
            new Part("visor",0,-9,-1,new Box[]{
                new Box(57,1,-1,-8,-1,2,8,2,2),
                new Box(103,32,-1,-6,-2,2,4,1,3),
            }),
        },
    };
}
