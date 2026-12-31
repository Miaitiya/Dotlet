package cn.oneuiplus.sms;

import java.io.*;
import java.util.*;

final class BrandIndex {
 static final class Entry {
  final String name,id;
  Entry(String name,String id){this.name=name;this.id=id;}
 }
 private final Map<String,Entry> rows=new HashMap<>();
 static BrandIndex parse(Reader input)throws IOException{
  BrandIndex out=new BrandIndex();
  BufferedReader r=new BufferedReader(input);
  String line;
  while((line=r.readLine())!=null){
   String[] f=line.split("\t",-1);
   if(f.length!=3||!f[0].matches("[+]?[0-9]{5,15}")||f[0].startsWith("106")||
       !Rules.address(f[0]).equals(f[0])||f[1].trim().isEmpty()||!f[2].matches("[0-9a-f]{16}")||
       out.rows.containsKey(f[0]))throw new IOException("Invalid brand row");
   out.rows.put(f[0],new Entry(f[1],f[2]));
  }
  return out;
 }
 // Incoming numbers already use Rules.address. Never use the SMS body for identity.
 Entry lookup(String number,boolean hasContact){
  return hasContact?null:rows.get(number);
 }
}
