package cn.oneuiplus.sms;
import java.util.*;
import static cn.oneuiplus.sms.AiMode.Block;
public class HistoryPlanTest {
 static int count;
 static void ok(boolean result){
  if(!result)throw new AssertionError("history check "+count);
  count++;
 }
 public static void main(String[] args){
  Map<String,Object> state=new HashMap<>();
  String id="555_666";
  Rules rules=new Rules("+10086\n-10011\n打瓦",true);
  Rules.Hit free=rules.check("12345","明天来吗？");
  ok(HistoryPlan.eligible(state,id,free,false));
  ok(!HistoryPlan.eligible(state,id,free,true));
  for(String n:new String[]{"10086","10011"})ok(!HistoryPlan.eligible(state,id,rules.check(n,"提醒"),false));
  for(String text:new String[]{"打瓦","登录验证码 005281","取件码 2-34-05","账户支出 7 元","优惠 退订回T"})
   ok(!HistoryPlan.eligible(state,id,rules.check("12345",text),false));
  for(boolean user:new boolean[]{true,false}){
   state.put("box:"+id,user);ok(!HistoryPlan.eligible(state,id,free,false));state.clear();
  }
  state.put(Features.binKey(id),789L);ok(!HistoryPlan.eligible(state,id,free,false));state.clear();
  HistoryPlan plan=new HistoryPlan();
  plan.add(id,Block.NONE,Block.SCAM);
  plan.add("556_666",Block.NONE,Block.STRICT_AD);
  plan.add("557_666",Block.MARKETING,Block.NONE);
  plan.add("558_666",Block.MARKETING,Block.STRICT_AD);
  plan.add("559_666",Block.NONE,Block.NONE);
  plan.add(id,Block.NONE,Block.SCAM);
  ok(plan.marketing==1&&plan.fraud==1&&plan.restored==1&&plan.changes.size()==3);
  HistoryPlan reverse=HistoryPlan.decode(plan.undo(),false);
  ok(reverse.marketing==1&&reverse.restored==2&&reverse.fraud==0);
  ok(HistoryPlan.decode(reverse.undo(),false).undo().equals(plan.undo()));
  HistoryPlan.Change c=reverse.changes.get(id);
  ok(!c.applies(state));
  state.put(AiMode.key(id),Block.SCAM.name());
  ok(c.applies(state));state.put("box:"+id,false);ok(!c.applies(state));
  state.remove("box:"+id);state.put(Features.binKey(id),5L);ok(!c.applies(state));
  try{HistoryPlan.decode(plan.undo(),true);throw new AssertionError();}catch(IllegalArgumentException expected){ok(true);}
  System.out.println(count+" history checks passed");
 }
}
