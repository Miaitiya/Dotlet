package cn.oneuiplus.sms;

import java.util.*;
import java.text.Normalizer;

/** Edits just the +number lines, retaining the legacy rule format and priority. */
final class AllowNumbers {
 static String number(String raw) {
  String value=Normalizer.normalize(raw,Normalizer.Form.NFKC).trim();
  if(value.indexOf('\n')>=0||value.indexOf('\r')>=0)
   throw new IllegalArgumentException("请一次输入一个号码");
  String key=Rules.address(value);
  if(!key.matches("[+]?[0-9]{3,18}")) throw new IllegalArgumentException("请输入完整号码，支持 3 至 18 位数字");
  return key;
 }
 static String update(String script,String raw,boolean add) {
  String n=number(raw);
  if(new Rules(script,true).allow.contains(n)==add) return script;
  String result;
  if(add){
   result=script+(script.isEmpty()||script.endsWith("\n")?"":"\n")+"+"+n;
  }else{
   List<String> lines=new ArrayList<>();
   for(String line:script.split("\n",-1)){
    String s=line.trim();
    if(s.startsWith("+")&&Rules.address(s.substring(1).trim()).equals(n)) continue;
    lines.add(line);
   }
   result=String.join("\n",lines);
  }
  new Rules(result,true);
  return result;
 }
}
