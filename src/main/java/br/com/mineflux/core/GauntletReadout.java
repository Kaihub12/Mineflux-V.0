package br.com.mineflux.core;

/** Read-only interpretation of the server's progression snapshot. No action authorization here. */
public final class GauntletReadout {
    public enum Socket { EMPTY, UNLOCKED, PREPARED }

    public static int preparedMask(int stage,int selected){
        int available=(1<<Math.clamp(stage,0,6))-1;
        int result=selected&available;
        return Integer.bitCount(result)<=3?result:0;
    }

    public static Socket socket(int index,int stage,int selected){
        if(index<0||index>=6||index>=stage)return Socket.EMPTY;
        return (preparedMask(stage,selected)&(1<<index))==0?Socket.UNLOCKED:Socket.PREPARED;
    }

    public static int remainingSeconds(long deadlineMillis,long nowMillis){
        if(deadlineMillis<=nowMillis)return 0;
        // 'until' is created from the snapshot's bounded 0..180 second wait.
        return (int)Math.ceilDiv(deadlineMillis-nowMillis,1000L);
    }

    private GauntletReadout(){}
}
