package cn.oneuiplus.sms;
import java.util.*;

public class DirectoryTest {
 static int n;
 static void check(boolean value){if(!value)throw new AssertionError("failed "+(n+1));n++;}
 public static void main(String[] args){
  Directory d=new Directory();
  d.add("+86 (138) 0000-3210","林小梅",1);
  d.add("008613800003210","林小梅",1);
  d.add("139-0000-9999","林小梅",0);
  d.add("12345","Lin Mei",0);
  d.add("+1 415 555 0181","MAY",0);
  d.add("12345;823","不能合并分机",1);d.add("9889"," ",0);
  check(d.byNumber.size()==4);check(d.find("小梅",20).size()==2);
  check(d.find("lInm",20).size()==1);check(d.find("lin MEI",20).size()==1);
  check(d.find("０３２１０",20).size()==1);check(d.find("+86 138",20).size()==1);
  check(d.find("0000",1).size()==1);check(d.find("",20).size()==4);
  check(d.find("9999",20).get(0).number.equals("13900009999"));
  check(d.find("may",20).get(0).number.equals("+14155550181"));
  check(Directory.digits("10086,10010").isEmpty());check(Directory.digits(null).isEmpty());
  check(Directory.initial("🍉同学").equals("🍉"));check(Directory.initial("小林").equals("小"));
  check(Directory.matches("lin","","Lin","123","正文"));
  check(Directory.matches("abc","","小张","123","今天ABC"));
  check(!Directory.matches("lin","","陌生人","123","你好"));
  String[] ids=Directory.merge(null,"1_123");check(ids.length==1);
  ids=Directory.merge(ids,"1_123");check(ids.length==1);
  ids=Directory.merge(ids,"2_123");check(ids.length==2);
  String[] part=Directory.subtract(ids,Collections.singleton("1_123"));check(part.length==1&&part[0].equals("2_123"));
  check(Directory.subtract(ids,Collections.singleton("3_123")).length==2);
  check(Directory.subtract(ids,new HashSet<>(Arrays.asList(ids))).length==0);
  String[] full=new String[1000];for(int i=0;i<full.length;i++)full[i]=i+"_1";
  String[] next=Directory.merge(full,"1000_1");check(next.length==1000&&next[0].equals("1_1"));
  System.out.println(n+" directory and notification checks passed");
 }
}
