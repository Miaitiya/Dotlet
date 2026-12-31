package cn.oneuiplus.sms;
import java.io.*;
import java.nio.file.*;
public class TopicTest{
 public static void main(String[] args)throws Exception{
  TopicModel m=new TopicModel(new FileInputStream("assets/topics.bin"));
  String expected=Files.readString(Path.of("training/expected.txt"));
  int n=0,correct=0;int[] counts=new int[8];
  for(String line:Files.readAllLines(Path.of("training/check.tsv"))){
   String s=line.substring(2);
   if(m.predict(s,false)!=expected.charAt(n)-'0')throw new AssertionError("export "+n);
   int y=line.charAt(0)-'0';
   if(TopicModel.classify(m,s)==y){correct++;counts[y]++;}
   n++;
  }
  if(n!=80||correct<64||TopicModel.classify(null,"验证码:536700")!=1||
    TopicModel.classify(null,"取件码 3-26-11")!=2||TopicModel.classify(null,"其他")!=7||
    TopicModel.classify(m,"")!=7)throw new AssertionError();
  if(TopicModel.classify(m,"【书店】您借阅的图书已到店，欢迎来取。")!=5||
     TopicModel.classify(m,"返程客票已退订")!=4)throw new AssertionError("ambiguous");
  for(String file:new String[]{"extra"}){
   int raw=0,hybrid=0,total=0;
   for(String row:Files.readAllLines(Path.of("training/"+file+".tsv"))){
    int y=row.charAt(0)-'0';String text=row.substring(2);total++;
    if(m.predict(text,false)==y)raw++;
    if(TopicModel.classify(m,text)==y)hybrid++;
   }
   System.out.println(file+" "+raw+" => "+hybrid+"/"+total);
  }
  System.out.println("Topics parity "+n+"/80, hybrid "+correct+"/"+n+" "+java.util.Arrays.toString(counts));
 }
}
