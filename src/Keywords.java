package cn.oneuiplus.sms;
import java.util.*;

// Keep the v0.2 text format. A paused keyword is an ignored comment in older versions.
final class Keywords {
 static final String PAUSED="#cnplus-paused: ";
 static final String[][] PRESETS={
  {"购物促销","限时抢购","领券立减","清仓特卖","优惠券即将过期","限时秒杀","全场特惠"},
  {"借贷推广","免息借款","低息贷款","贷款秒批","点击提额","借款额度已激活","立即提现"},
  {"兼职刷单","刷单返现","兼职日结","加微领红包","日赚千元","点赞返佣","垫付返利"},
  {"退订话术","退订回T","回T退订","回复TD退订","拒收请回复","回N退订","退订请回复"}
 };
 static final class Item {
  final int line;final String value;final boolean enabled;
  Item(int i,String text,boolean active){line=i;value=text;enabled=active;}
 }
 final List<Item> items=new ArrayList<>();
 private final ArrayList<String> lines=new ArrayList<>();
 Keywords(String original){
  for(String raw:original.split("\n",-1)){
   String s=raw.trim();
   if(s.isEmpty())continue;
   boolean disabled=s.startsWith(PAUSED);
   String text=disabled?s.substring(PAUSED.length()).trim():s;
   if(!text.isEmpty()&&"+-/#".indexOf(text.charAt(0))<0&&!Rules.clean(text).isEmpty()&&text.length()<=80)
    items.add(new Item(lines.size(),text,!disabled));
   lines.add(raw);
  }
 }
 static String validate(String value){
  String s=value.trim();
  if(s.length()>80||s.indexOf('\n')>=0||s.indexOf('\r')>=0)throw new IllegalArgumentException("每行填写一个词，最多 80 个字符");
  if(s.isEmpty()||Rules.clean(s).isEmpty())throw new IllegalArgumentException("请填写有实际内容的关键词");
  if("+-/#".indexOf(s.charAt(0))>=0)throw new IllegalArgumentException("请用普通文字开头，号码和正则请在高级规则中设置");
  return s;
 }
 String change(Item old,String value,boolean enabled){
  ArrayList<String> next=new ArrayList<>(lines);
  if(value==null)next.remove(old.line);
  else{
   String text=validate(value);
   for(Item i:items)if(i!=old&&Rules.clean(i.value).equals(Rules.clean(text)))
    throw new IllegalArgumentException("已存在相同关键词，可在列表中开启或编辑");
   String line=(enabled?"":PAUSED)+text;
   if(old==null)next.add(line);else next.set(old.line,line);
  }
  return checked(next);
 }
 String addMany(String input){
  ArrayList<String> next=new ArrayList<>(lines);
  Set<String> used=new HashSet<>();
  for(Item i:items)used.add(Rules.clean(i.value));
  int added=0;
  for(String part:input.split("[\\r\\n，,、；;]+")){
   if(part.trim().isEmpty())continue;
   String w=validate(part);
   if(used.add(Rules.clean(w))){next.add(w);added++;}
  }
  if(added==0)throw new IllegalArgumentException(input.trim().isEmpty()?"请输入关键词":"没有新词，重复或已停用的词请在列表中管理");
  return checked(next);
 }
 private static String checked(ArrayList<String> list){
  String text=String.join("\n",list);
  new Rules(text,true);
  return text;
 }
}
