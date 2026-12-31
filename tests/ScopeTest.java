package cn.oneuiplus.sms;
import java.util.*;
public class ScopeTest {
 static int count;
 static void check(boolean ok){if(!ok)throw new AssertionError("check "+(count+1));count++;}
 static void rejects(Runnable cmd){
  try{cmd.run();throw new AssertionError("expected invalid argument");}
  catch(IllegalArgumentException ok){count++;}
 }
 public static void main(String[] args){
  for(boolean junk:new boolean[]{true,false})for(boolean archive:new boolean[]{true,false}){
   check(Scope.visible(junk,archive,true,false)==junk);
   check(Scope.visible(junk,archive,false,false)==(!junk&&!archive));
   check(Scope.visible(junk,archive,false,true)==(!junk&&archive));
  }
  check(!Scope.key(true,"mute","10086").equals(Scope.key(false,"mute","10086")));
  check(!Scope.key(false,"archive","10086").equals(Scope.key(false,"pin","10086")));
  Set<String> set=new LinkedHashSet<>();
  check(!Scope.every(set,s->true));
  Scope.toggle(set,"A");Scope.toggle(set,"B");check(set.size()==2);
  check(!Scope.every(set,s->s.equals("A")));
  Scope.toggle(set,"B");check(Scope.every(set,s->s.equals("A")));
  Scope.toggle(set,"A");check(set.isEmpty());
  for(int i=0;i<=6;i++)check(Scope.canDelete(i)==(i==1||i==2||i==5));
  check(Scope.where(2,true).equals("type IN (1,2,5) AND locked=0 AND ((_id=? AND date=?) OR (_id=? AND date=?))"));
  check(Scope.where(1,false).equals("type=1 AND ((_id=? AND date=?))"));
  check(Scope.where(80,false).chars().filter(c->c=='?').count()==160);
  check(Arrays.equals(Scope.args(Arrays.asList("6_123","7_456")),new String[]{"6","123","7","456"}));
  rejects(()->Scope.where(0,true));rejects(()->Scope.where(101,true));
  rejects(()->Scope.args(Arrays.asList("demo1")));rejects(()->Scope.args(Arrays.asList("2_4_6")));
  System.out.println(count+" scope checks passed");
 }
}
