package br.com.mineflux.core.qa;
public final class AdminRequestIdentityTest{
 public static void main(String[] args){
  int count=0;
  for(int i=0;i<10000;i++){
   String old=AdminRequestIdentity.create(),preview=AdminRequestIdentity.create(),commit=AdminRequestIdentity.create();
   if(!AdminRequestIdentity.canonical(old)||!AdminRequestIdentity.matches(preview,preview)||!AdminRequestIdentity.matches(commit,commit))throw new AssertionError("canonical");
   if(AdminRequestIdentity.matches(preview,old)||AdminRequestIdentity.matches(commit,preview)||AdminRequestIdentity.matches(commit,old)||AdminRequestIdentity.matches("",commit)||AdminRequestIdentity.matches(commit,""))throw new AssertionError("late/duplicate");
   count+=8;
  }
  for(String malformed:new String[]{"","0","1-1-1-1-1","not a token","FFFFFFFF-FFFF-FFFF-FFFF-FFFFFFFFFFFF"})
   if(AdminRequestIdentity.canonical(malformed))throw new AssertionError("accepted malformed");
  System.out.println("PASS correlation UUID: "+count+" assertions + malformed");
 }
}
