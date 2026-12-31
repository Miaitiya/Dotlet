package cn.oneuiplus.sms;
public class RuleTest {
 static int n;
 static void test(Rules r,String sender,String s,String type){
  String t=r.check(sender,s).type;
  if(!type.equals(t))throw new AssertionError(s+" => "+t);
  n++;
 }
 public static void main(String[] ignored){
  Rules r=new Rules("+10010\n-10699999\n特殊推广\n/招[商工]|高薪\n",true);
  String sender="10688888";
  String[][] cases={
   {"限 时 抢 购，回ＴＤ退订","营销"},{"超值 优\u200B惠，拒收请回复 T","营销"},
   {"刷单，返现","拦截"},{"兼职 日结 加微","拦截"},{"低息贷款申请","营销"},
   {"限时优惠，取件码 55-121，回复TD退订","取件"},{"【测试】您的验证码为 １２３４５６，请勿泄露","验证"},
   {"尾号1234消费88元，回复TD退订优惠","交易"},{"特 殊 推 广","拦截"},{"正在招工","拦截"},
   {"400819 为您的验证码","验证"},{"高薪","拦截"},{"您的快递已到","短信"},
   {"回复 TD 退订","短信"},{"请到楼下取外卖","短信"},{"明天去银行问问贷款","短信"},
   {"限时优惠","短信"},{"","短信"},{"OTP 980726","验证"},{"Sale today, unsubscribe","营销"},
   {"会议改到9点，请回复","短信"},{"您有专属额度，可立即提现","营销"},{"验证码规则已更新","短信"}};
  for(String[] c:cases)test(r,sender,c[0],c[1]);
  test(r,"+86 10010","限时优惠 回TD退订","短信");
  test(r,"008610699999","你好","拦截");
  test(new Rules("+12345\n-12345",true),"12345","刷单返现","短信");
  test(new Rules("关键词",false),"123","低息贷款","短信");
  test(new Rules("关键词",false),"123","关键 词","拦截");
  for(String bad:new String[]{"/(x+)+","/","/[","-abc","/aa|","︰","/ab.*"})try{
    new Rules(bad,true);throw new AssertionError("accepted "+bad);
  }catch(IllegalArgumentException ok){n++;}
  System.out.println(n+" rule cases passed");
 }
}
