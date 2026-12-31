package cn.oneuiplus.sms;
import java.io.*;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** Standalone 8-way linear classifier. Never used for blocking, trust or deletion. */
final class TopicModel {
 static final String[] NAMES={"个人消息","验证码","快递外卖","金融消费","交通出行","生活服务","商业营销","其他通知"};
 static final int OTHER=7;
 private final float scale;
 private final float[] bias=new float[8];
 private final int[] keys;
 private final byte[] weights;
 private static final Pattern DIGITS=Pattern.compile("[0-9]+"),DROP=Pattern.compile("[^a-z\\u3400-\\u9fff#]");
 TopicModel(InputStream in)throws IOException{
  try(DataInputStream d=new DataInputStream(new BufferedInputStream(in))){
   if(d.readInt()!=0x44545031)throw new IOException();
   int n=d.readInt();
   if(n<1||n>50000||d.readInt()!=8)throw new IOException();
   scale=d.readFloat();
   for(int i=0;i<8;i++)bias[i]=d.readFloat();
   keys=new int[n];weights=new byte[n*8];
   for(int i=0;i<n;i++){
    keys[i]=d.readInt()^Integer.MIN_VALUE;
    if(i>0&&keys[i]<=keys[i-1])throw new IOException();
    d.readFully(weights,i*8,8);
   }
  }
 }
 static String limit(String s){return s==null?"":s.substring(0,Math.min(s.length(),240));}
 int predict(String input,boolean conservative){
  String s=Normalizer.normalize(limit(input),Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
  s=DROP.matcher(DIGITS.matcher(s).replaceAll("#")).replaceAll("");
  int[] features=new int[2*s.length()];int size=0;
  for(int i=0;i<s.length();i++){
   features[size++]=s.charAt(i);
   if(i>0)features[size++]=(s.charAt(i-1)<<16)|s.charAt(i);
  }
  Arrays.sort(features,0,size);
  int[] sum=new int[8];int count=0;
  for(int i=0;i<size;i++){
   if(i>0&&features[i]==features[i-1])continue;
   int k=Arrays.binarySearch(keys,features[i]^Integer.MIN_VALUE);
   if(k<0)continue;
   count++;
   for(int j=0;j<8;j++)sum[j]+=weights[k*8+j];
  }
  int y=OTHER;double top=-1e20,next=top,t=scale/Math.sqrt(Math.max(1,count));
  for(int j=0;j<8;j++){
   double v=bias[j]+sum[j]*t;
   if(v>top){next=top;top=v;y=j;}else if(v>next)next=v;
  }
  return conservative&&(count<2||top-next<.18)?OTHER:y;
 }
 // Require an action (or an unambiguous notice), not just a brand or a single "退订".
 private static final Pattern PROMO=Pattern.compile("回复.{0,5}(退订|拒收)|退订(回|请|发|指令)|拒收请回复|限时(抢|特|领|优)|秒杀|开抢|满减券|领券|专享(价|优惠|福利|红包)|全场.{0,5}(折|优惠|特价)|买.送.");
 private static final Pattern AUTH=Pattern.compile("(授权码|确认码|通行密码|验证口令|动态口令|核验码|校验密码|一次性密码).{0,7}[0-9]{4,8}");
 private static final Pattern ACCOUNT=Pattern.compile("反诈|谨防诈骗|安全提醒|切勿.{0,8}验证码|验证(已)?失败|请勿.{0,5}共享屏幕");
 private static final Pattern PUBLIC=Pattern.compile("借阅|图书馆.{0,8}(提醒|通知|预约)|馆藏|图书.{0,6}(到店|到期|归还)|挂号|门诊|诊室|就诊|缴纳.{0,3}[水电燃气]费|网络故障|宽带.{0,4}(工单|报障|维修)|(?:流量|话费).{0,5}(不足|剩余)|停水|停电|天气预警");
 private static final Pattern TRIP=Pattern.compile("接站|乘机|登机口|客票|列车|检票|候补车票|航班|网约车|顺风车|出租车|上车点|乘车点|出发站|值机|违停|公交.{0,4}(换乘|发车)");
 private static final Pattern DELIVERY=Pattern.compile("骑手|取餐|派件|快件|快递员|运单|取货|代收点|自提点|包裹|取件|驿站|外卖.{0,6}(送达|放在)|配送员");
 private static final Pattern PAYMENT=Pattern.compile("(付款|支付|转账|扣款|入账|到账|消费|还款|支出|实际扣|余额).{0,9}[0-9.]+元|信用卡.{0,6}账单|银行卡.{0,4}(扣|支付)|支付已撤销");
 static int classify(TopicModel model,String input){
  String s=limit(input);
  if(!Features.pickup(s).isEmpty())return 2;
  if(!Features.code(s).isEmpty())return 1;
  if(AUTH.matcher(s).find())return 1;
  if(ACCOUNT.matcher(s).find())return OTHER;
  if(PROMO.matcher(s).find())return 6;
  if(PAYMENT.matcher(s).find())return 3;
  if(PUBLIC.matcher(s).find())return 5;
  if(TRIP.matcher(s).find())return 4;
  int prediction=model==null?OTHER:model.predict(s,true);
  if(prediction==1&&!DIGITS.matcher(s).find())return OTHER;
  if(prediction!=0&&DELIVERY.matcher(s).find())return 2;
  return prediction;
 }
}
