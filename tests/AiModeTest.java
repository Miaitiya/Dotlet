package cn.oneuiplus.sms;
import static cn.oneuiplus.sms.AiMode.*;
import static cn.oneuiplus.sms.AiText.Hint.*;
import static cn.oneuiplus.sms.AiMode.Block;
public class AiModeTest {
 static int total;
 static void check(boolean ok){total++;if(!ok)throw new AssertionError("case "+total);}
 public static void main(String[] args){
  Rules r=new Rules("+10086\n-10010\n测试词",true);
  Rules.Hit pass=r.check("10681234","全场半价");
  check(from(null)==BALANCED);check(from("bad")==CONSERVATIVE);
  check(pass.aiCandidate);
  for(AiMode mode:AiMode.values()){
   check(from(mode.name())==mode);
   check(mode.decide(pass,NONE,NONE)==Block.NONE);
   check(mode.decide(pass,FRAUD,CHECK)==Block.NONE);
   check(mode.decide(pass,AD,AD)==(mode==CONSERVATIVE?Block.NONE:mode==BALANCED?Block.MARKETING:Block.STRICT_AD));
   check(mode.decide(pass,FRAUD,FRAUD)==(mode==STRICT?Block.SCAM:Block.NONE));
   check(mode.decide(pass,FRAUD,AD)==(mode==STRICT?Block.STRICT_AD:Block.NONE));
   for(Rules.Hit h:new Rules.Hit[]{
    r.check("+8610086","测试词"),r.check("10010","今天见"),
    r.check("10681234","测试词"),r.check("10681234","限时促销，退订回T"),
    r.check("10681234","登录验证码 654321，测试词"),
    r.check("10681234","取件码 23-06-56，测试词"),
    r.check("10681234","账户消费100元，测试词")}){
     check(!h.aiCandidate);
     check(mode.decide(h,AD,AD)==Block.NONE);
     check(mode.decide(h,FRAUD,FRAUD)==Block.NONE);
   }
  }
  check(Block.saved(null)==Block.NONE);check(Block.saved("junk")==Block.NONE);
  for(Block b:Block.values())check(Block.saved(b.name())==b);
  System.out.println(total+" mode checks passed");
 }
}