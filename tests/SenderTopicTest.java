package cn.oneuiplus.sms;
import java.io.*;
public class SenderTopicTest {
 public static void main(String[] args) throws Exception {
  TopicModel m=new TopicModel(new FileInputStream("assets/topics.bin"));
  String chat="我在楼下了，你拿把伞下来呗";
  if(SenderTopic.classify(m,"13900001234",chat,null)!=0 ||
     SenderTopic.classify(m,"10010",chat,null)!=5 ||
     SenderTopic.classify(m,"Apple",chat,null)!=7 ||
     SenderTopic.classify(m,"1069123456","【Apple】"+chat,null)!=7 ||
     SenderTopic.classify(m,"1069123456","【Apple】验证码为 825146",null)!=1 ||
     SenderTopic.classify(m,"10010","会员限时抢购，退订回T",null)!=6)
    throw new AssertionError();
  System.out.println("Sender topic checks passed");
 }
}
