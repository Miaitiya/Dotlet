package cn.oneuiplus.sms;
import java.util.*;
import java.util.regex.*;
import java.text.Normalizer;
final class Rules {
 static String address(String s){
  String n=s.replaceAll("[\\s()-]","");
  return n.matches("\\+86[0-9]{5,15}")?n.substring(3):n.matches("0086[0-9]{5,15}")?n.substring(4):n;
 }
 static String clean(String t){
  return Normalizer.normalize(t,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
   .replaceAll("[\\p{Cf}\\p{Z}\\p{P}\\s]+","");
 }
 static final class Hit{
  final String type,reason;
  final boolean aiCandidate;
  Hit(String t,String r){this(t,r,false);}
  private Hit(String t,String r,boolean candidate){type=t;reason=r;aiCandidate=candidate;}
  boolean filtered(){return "拦截".equals(type)||"营销".equals(type);}
 }
 final Set<String> allow=new HashSet<>(),deny=new HashSet<>();
 final List<String> words=new ArrayList<>();
 final List<Pattern> patterns=new ArrayList<>();
 final boolean auto;
 Rules(String script,boolean smart){
  auto=smart;
  if(script.length()>4096)throw new IllegalArgumentException("规则超过 4096 个字符");
  int count=0;
  for(String line:script.split("\\n")){
   String s=line.trim();if(s.isEmpty()||s.startsWith("#"))continue;
   if(++count>64||s.length()>80)throw new IllegalArgumentException("最多 64 条规则，每条最多 80 个字符");
   String arg=s.substring(1).trim();
   if(s.startsWith("+")||s.startsWith("-")){
    String key=address(arg);
    if(!key.matches("\\+?[0-9]{3,18}"))throw new IllegalArgumentException("请检查号码");
    (s.startsWith("+")?allow:deny).add(key);
   }else if(s.startsWith("/")){
    if(arg.isEmpty()||arg.matches(".*[()*+?{}\\\\^$].*"))throw new IllegalArgumentException("正则只支持文字、点号、字符集和竖线分支");
    try{
     Pattern p=Pattern.compile(arg,Pattern.CASE_INSENSITIVE);
     if(p.matcher("").find())throw new IllegalArgumentException("正则不能匹配空文本");
     patterns.add(p);
    }catch(PatternSyntaxException e){throw new IllegalArgumentException("正则格式错误");}
   }else{
    String w=clean(s); if(w.isEmpty())throw new IllegalArgumentException("关键词不能为空");
    words.add(w);
   }
  }
 }
 static boolean any(String s,String... keys){for(String w:keys)if(s.contains(w))return true;return false;}
 Hit check(String sender,String body){
  String n=address(sender),s=clean(body);
  if(allow.contains(n))return new Hit("短信","白名单");
  if(deny.contains(n))return new Hit("拦截","号码黑名单");
  if(!Features.code(body).isEmpty()||Pattern.compile("(验证码|动态密码|校验码|登录码|verificationcode|otp).{0,9}[0-9]{4,8}|[0-9]{4,8}(为您|是您|您的|为您的)?(验证码|动态密码|校验码)").matcher(s).find())
   return new Hit("验证","验证码保护");
  if(any(s,"取件码","取货码","提货码","凭码取件","已放入快递柜"))return new Hit("取件","取件通知保护");
  if(any(s,"支出","入账","消费","扣款","转账成功","交易成功","账户余额")&&any(s,"元","人民币","余额","尾号"))return new Hit("交易","交易通知保护");
  for(String w:words)if(s.contains(w))return new Hit("拦截","关键词 · "+w);
  for(Pattern p:patterns)if(p.matcher(s).find())return new Hit("拦截","自定义正则");
  if(auto){
   boolean opt=any(s,"退订","拒收请","回t取消","回复td","回td","回t退","退回t","取消请回","unsubscribe");
   boolean ad=any(s,"促销","折扣","限时","抢购","优惠","领券","红包","折起","清仓","特惠","秒杀","满减","免费领","立减","sale","coupon","discount");
   boolean loan=any(s,"借款","贷款","放款","授信","额度","秒批");
   boolean money=any(s,"低息","免息","日息","申请","领取","激活","提现","点击","到账","利率");
   if(any(s,"刷单","兼职","日赚")&&any(s,"佣金","加微","返现","日结","返利"))return new Hit("拦截","疑似刷单招揽");
   if(loan&&(opt||money))return new Hit("营销","借贷推广");
   if(ad&&opt)return new Hit("营销","营销内容和退订指令");
  }
  return new Hit("短信","未命中规则",true);
 }
}
