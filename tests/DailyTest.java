package cn.oneuiplus.sms;
import java.util.*;
public class DailyTest {
 public static void main(String[] args){
  String code="登录验证码 210075，5 分钟内有效";
  if(!Features.disposableCode(code))throw new AssertionError("login");
  if(!Features.disposableCode("Your verification code is 123456"))throw new AssertionError("English");
  for(String s:new String[]{"消费","付款","支付","交易","订单","取件","快递","预约","车票","退订","银行入账","凭证"})
   if(Features.disposableCode(s+code))throw new AssertionError(s);
  if(Features.disposableCode("取件码 123456")||Features.disposableCode("验证码 123456，验证码 123457"))throw new AssertionError("ambiguous");
  Map<String,Object> prefs=new HashMap<>();prefs.put("protected:demo1",true);
  if(!HistoryPlan.manualOrHidden(prefs,"demo1"))throw new AssertionError("local lock");
  System.out.println("Daily checks passed");
 }
}
