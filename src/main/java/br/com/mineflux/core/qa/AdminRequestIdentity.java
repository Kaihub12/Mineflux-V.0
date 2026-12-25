package br.com.mineflux.core.qa;
import java.util.UUID;
/** Client/server correlation only; not an authorization credential or mutation nonce. */
public final class AdminRequestIdentity {
    public static String create(){return UUID.randomUUID().toString();}
    public static boolean canonical(String value){
        if(value==null||value.length()!=36)return false;
        try{return UUID.fromString(value).toString().equals(value);}catch(IllegalArgumentException bad){return false;}
    }
    public static boolean matches(String expected,String received){
        return canonical(expected)&&expected.equals(received);
    }
    private AdminRequestIdentity(){}
}
