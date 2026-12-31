package cn.oneuiplus.sms;

public class AllowNumbersTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static void invalid(String v){
  try {AllowNumbers.update("",v,true);throw new AssertionError();}
  catch(IllegalArgumentException expected){}
 }
 public static void main(String[] args){
  String n="106810001234",body="促销优惠，退订回T";
  String orig="# 说明\n#cnplus-paused: 暂停\n优惠\n/促销\n-10086\n+10010";
  String updated=AllowNumbers.update(orig,"+86 "+n,true);
  check(new Rules(orig,true).check(n,body).filtered());
  Rules r=new Rules(updated,true);
  check(!r.check(n,body).filtered());
  check(!r.check("0086"+n,body).filtered());
  check(r.check(n+"0",body).filtered());
  check(r.allow.size()==2);
  check(updated.equals(AllowNumbers.update(updated,n,true)));
  check(orig.equals(AllowNumbers.update(updated,n,false)));
  check(AllowNumbers.update(updated+"\n++86"+n,n,false).equals(orig));
  check(AllowNumbers.number("＋８６ (１３８) ００００-００００").equals("13800000000"));
  check(new Rules(AllowNumbers.update(orig,"10086",true),true).check("10086",body).reason.equals("白名单"));
  check(new Rules(AllowNumbers.update(AllowNumbers.update(orig,"10086",true),"10086",false),true).check("10086",body).filtered());
  String intl=AllowNumbers.update(orig,"+14155550100",true);
  check(new Rules(intl,true).allow.contains("+14155550100"));
  check(!new Rules(AllowNumbers.update("","10086",true),true).check("10086","贷款额度已到账，退订回T").filtered());
  invalid("106*");invalid("1");invalid("123\n456");invalid("号码");invalid("1234567890123456789");
  String full="";for(int i=0;i<64;i++)full+="词"+i+"\n";
  try{AllowNumbers.update(full,n,true);throw new AssertionError();}catch(IllegalArgumentException expected){}
  System.out.println("19 allow-list checks passed");
 }
}
