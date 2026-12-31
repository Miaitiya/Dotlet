package cn.oneuiplus.sms;
import java.util.*;
public class KeywordTest {
 static int cases;
 static void ok(boolean b){if(!b)throw new AssertionError("Case "+(cases+1));cases++;}
 static void bad(Runnable r){
  try{r.run();throw new AssertionError("Accepted invalid rule");}
  catch(IllegalArgumentException good){cases++;}
 }
 public static void main(String[] args){
  String base="# owner\nfoldoffer\n+10086\n-10681111\n/招[商工]|返利";
  Keywords k=new Keywords(base);
  ok(k.items.size()==1&&k.items.get(0).enabled);
  String a=k.addMany("限时抢购，低息贷款;领券立减、ＦｏｌｄＯｆｆｅｒ,限 时 抢 购\n退订回T");
  ok(new Keywords(a).items.size()==5);
  Rules r=new Rules(a,false);
  ok(r.check("10688","限 时\u200b 抢-购").filtered());
  ok(r.check("10688","限时抢购，取件码 785-159").type.equals("取件"));
  ok(r.check("10688","退订回Ｔ。登录验证码 237581").type.equals("验证"));
  ok(r.check("10688","账户消费23元 优惠退订回t").type.equals("交易"));
  ok(!r.check("10086","限时抢购").filtered());
  ok(r.check("10681111","hi").filtered());
  ok(r.check("10689","招工").filtered());
  ok(r.check("999","Ｆｏｌｄ ＯＦＦＥＲ").filtered());
  Keywords q=new Keywords(a);
  String off=q.change(q.items.get(0),q.items.get(0).value,false);
  ok(!new Rules(off,true).check("10688","foldoffer").filtered());
  Keywords x=new Keywords(off);
  ok(x.items.size()==5&&!x.items.get(0).enabled);
  String on=x.change(x.items.get(0),"优惠已到账",true);
  ok(new Rules(on,false).check("10688","优惠已到账").filtered());
  Keywords y=new Keywords(on);
  String del=y.change(y.items.get(0),null,false);
  ok(!new Rules(del,false).check("10688","优惠已到账").filtered());
  ok(del.contains("/招[商工]|返利")&&del.contains("+10086")&&del.contains("# owner"));
  bad(()->k.addMany("/a"));bad(()->k.addMany("-10622"));bad(()->k.addMany("关键词、-110"));
  bad(()->k.addMany("；，，"));bad(()->k.addMany("Fold Offer"));bad(()->k.addMany("!!!"));
  bad(()->q.change(q.items.get(0),"限 时抢购",true));
  StringBuilder words=new StringBuilder();
  for(String[] pack:Keywords.PRESETS)for(int i=1;i<pack.length;i++)words.append(pack[i]).append('\n');
  String all=new Keywords("").addMany(words.toString());
  ok(new Keywords(all).items.size()==24);
  Rules loaded=new Rules(all,false);
  for(String w:all.split("\n")){
   ok(loaded.check("1068899","活动短信 "+w).filtered());
   ok(!loaded.check("1068899","登录验证码 482913，"+w).filtered());
   ok(!loaded.check("1068899","取件码 32-5-8，"+w).filtered());
   ok(!loaded.check("1068899","尾号7806支出50元，"+w).filtered());
  }
  ok(!new Rules("",true).check("10688","如需退订回T").filtered());
  System.out.println(cases+" keyword checks passed");
 }

}
