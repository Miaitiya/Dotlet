package cn.oneuiplus.sms;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;
final class Features {
 private static final String WORD="(?:短信验证码|验证码|校验码|认证码|动态密码|动态码|登录码|安全码|verification\\s*code|security\\s*code|one[- ]time (?:password|code)|\\botp\\b)";
 private static final String NUM="(?<![0-9])([0-9]{4,8}|[0-9]{3}[ \\-][0-9]{3}|[0-9]{2} [0-9]{2} [0-9]{2})(?![0-9]|[ \\-][0-9]|[.][0-9]|\\s*(?:元|分钟|秒|小时|天))";
 private static final Pattern AFTER=Pattern.compile(WORD+"[\\s:：为是\\[\\]【】()（）,，、-]{0,10}(?:is\\s*[: ]*)?"+NUM,Pattern.CASE_INSENSITIVE);
 private static final Pattern BEFORE=Pattern.compile(NUM+"[\\s,，:：。!！】\\]]{0,5}(?:是|为|is )?\\s*(?:您|你|your )?的?\\s*(?:登录|手机|短信|本次)?"+WORD,Pattern.CASE_INSENSITIVE);
 static String code(String text){
  if(text==null)return "";
  String s=Normalizer.normalize(text,Normalizer.Form.NFKC).replaceAll("\\p{Cf}","");
  String result="";
  for(Pattern p:new Pattern[]{AFTER,BEFORE}){
   Matcher m=p.matcher(s);
   while(m.find()){
    String found=m.group(1).replace(" ","").replace("-","");
    if(!result.isEmpty()&&!result.equals(found))return "";
    result=found;
   }
  }
  return result;
 }
 // Only extract explicitly labelled pickup codes. Never infer one from a phone or order number.
 private static final Pattern PICKUP=Pattern.compile(
  "(?:取件码|提货码|取货码|取餐码|取件密码|取包码|取柜码|凭码取件)"+
  "[\\s:为是\\[【(]{0,8}([a-zA-Z0-9]{1,8}(?:-[a-zA-Z0-9]{1,6}){0,3})"+
  "(?![a-zA-Z0-9_-]|[.,/、\\s]+[a-zA-Z0-9]|\\s*(?:元|分钟|小时|天|秒))");
 static String pickup(String text){
  if(text==null)return "";
  String s=Normalizer.normalize(text,Normalizer.Form.NFKC).replaceAll("\\p{Cf}","");
  Matcher m=PICKUP.matcher(s);
  String found="";
  while(m.find()){
   String candidate=m.group(1);
   String flat=candidate.replace("-","");
   if(flat.length()<3||flat.length()>10||!flat.matches(".*[0-9].*")
     ||candidate.matches("(?:19|20)[0-9]{2}-[0-9]{1,2}-[0-9]{1,2}")
     ||(!found.isEmpty()&&!found.equals(candidate)))return "";
   found=candidate;
  }
  return found;
 }
 static boolean disposableCode(String body){
  if(body==null||body.length()>240||code(body).isEmpty())return false;
  return !Rules.any(Rules.clean(body),"支出","消费","付款","支付","入账","转账","扣款","还款","交易","余额","订单","快递","取件","取餐","提货","车票","航班","退款","账单","凭证","退订","收款","合同","预约");
 }
 static boolean valid(int id){return id>=0&&id<Integer.MAX_VALUE;}
 // An inactive explicit choice or an unavailable original card must be resolved by the user.
 static int route(List<Integer> active,Integer manual,int incoming,int fallback){
  if(manual!=null)return active.contains(manual)?manual:-1;
  if(valid(incoming))return active.contains(incoming)?incoming:-1;
  if(active.contains(fallback))return fallback;
  return active.size()==1?active.get(0):-1;
 }
 static String keepKey(String id){return "keepRestored:"+id;}
 static String binKey(String id){return "recycle:"+id;}
 static boolean trashable(int type,boolean locked){return Scope.canDelete(type)&&!locked;}
}
