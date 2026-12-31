package cn.oneuiplus.sms;

import java.text.Normalizer;
import java.util.*;

final class Directory {
 static String text(String s){
  return s==null?"":Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
   .replaceAll("[\\p{Cf}\\p{Z}\\s]+","");
 }
 static String digits(String value){
  String n=Rules.address(text(value).replaceAll("[.‐‑–—]",""));
  return n.matches("[+]?[0-9]{3,15}")?n:"";
 }
 static String queryDigits(String value){
  String raw=text(value).replaceAll("[() .‐‑–—-]","");
  if(raw.matches("(?:[+]86|0086)[0-9]+"))return raw.substring(raw.startsWith("+")?3:4);
  return digits(raw);
 }
 static String initial(String s){
  if(s==null||s.isEmpty())return "信";
  return s.substring(0,s.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT);
 }
 static final class Entry {
  final String number,name,index;
  final long photo;
  Entry(String n,String title,long photoId){number=n;name=title;index=text(title);photo=photoId;}
  boolean matches(String query,String numeric){
   return index.contains(query)||(!numeric.isEmpty()&&number.contains(numeric))||number.contains(query);
  }
 }
 final LinkedHashMap<String,Entry> byNumber=new LinkedHashMap<>();
 void add(String raw,String name,long photoId){
  String n=digits(raw);
  if(n.isEmpty()||name==null||name.trim().isEmpty())return;
  Entry prev=byNumber.get(n);
  if(prev!=null&&(prev.photo!=0||!prev.name.equals(name.trim())))return;
  byNumber.put(n,new Entry(n,name.trim(),photoId));
 }
 List<Entry> find(String input,int limit){
  String q=text(input),digits=queryDigits(input);
  List<Entry> out=new ArrayList<>();
  for(Entry e:byNumber.values()){
   if(out.size()>=limit)break;
   if(e.matches(q,digits))out.add(e);
  }
  return out;
 }
 static boolean matches(String q,String numeric,String name,String n,String body){
  return q.isEmpty()||text(name).contains(q)||n.contains(q)||(!numeric.isEmpty()&&n.contains(numeric))||text(body).contains(q);
 }
 static String[] merge(String[] old,String key){
  LinkedHashSet<String> ids=new LinkedHashSet<>();
  if(old!=null)Collections.addAll(ids,old);
  ids.add(key);
  while(ids.size()>1000)ids.remove(ids.iterator().next());
  return ids.toArray(new String[0]);
 }
 static String[] subtract(String[] old,Set<String> gone){
  List<String> left=new ArrayList<>();
  for(String id:old)if(!gone.contains(id))left.add(id);
  return left.toArray(new String[0]);
 }
}
