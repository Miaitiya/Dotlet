package cn.oneuiplus.sms;
import java.util.*;
public class FeaturesTest {
 static int checks;
 static void yes(boolean ok){if(!ok)throw new AssertionError("case "+(checks+1));checks++;}
 static void eq(String msg,String expected){
  String result=Features.code(msg);if(!result.equals(expected))throw new AssertionError(msg+" -> "+result);
  checks++;
 }
 public static void main(String[] args){
  eq("登录验证码 096235，5 分钟内有效。","096235");
  eq("验证码：【０３８４】","0384");eq("您的验证码为 323 496，请保密","323496");
  eq("校验码: 12345678","12345678");eq("163842是您的验证码","163842");
  eq("Your verification code is 3628","3628");eq("Your OTP: 987654","987654");
  eq("268215 is your verification code","268215");eq("动态密码 72 05 91","720591");
  eq("验证码为 13812345678","");eq("订单号 87654321","");eq("验证码 346","");eq("取件码 4-5-6137","");
  eq("尾号 1234 账户消费 5678 元","");eq("验证码1234，验证码5678","");eq("验证码 2000元","");eq("验证码：","");eq("验证码 123456789","");
  eq("短信验证码 834-147","834147");eq("验证码 1234，验证码 1234","1234");
  yes(!new Rules("限时抢购",true).check("10001","验证码 386 291，限时抢购").filtered());
  yes(new Rules("-10001",true).check("10001","验证码 123456").filtered());
  List<Integer> two=Arrays.asList(27,42),one=Arrays.asList(27);
  yes(Features.route(two,null,42,27)==42);yes(Features.route(two,27,42,42)==27);
  yes(Features.route(two,42,27,27)==42);yes(Features.route(one,42,27,27)==-1);
  yes(Features.route(one,null,42,27)==-1);yes(Features.route(two,null,-1,42)==42);
  yes(Features.route(two,null,-1,-1)==-1);yes(Features.route(one,null,-1,-1)==27);
  yes(Features.route(Collections.emptyList(),null,-1,42)==-1);yes(!Features.valid(Integer.MAX_VALUE));
  yes(!Features.valid(-1));yes(Features.valid(0));yes(Features.valid(42));
  for(int i=1;i<=6;i++){yes(!Features.trashable(i,true));yes(Features.trashable(i,false)==(i==1||i==2||i==5));}
  yes(!Features.binKey("1_160").equals(Features.binKey("1_161")));
  yes(!Features.binKey("demo2").equals(Features.binKey("2_160")));
  System.out.println(checks+" feature checks passed");
 }
}
