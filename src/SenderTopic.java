package cn.oneuiplus.sms;

import java.text.Normalizer;
import java.util.regex.*;

/** Applies sender context to browsing only. A signature is never evidence of trust. */
final class SenderTopic {
 private static final Pattern SERVICE=Pattern.compile("(?:106[0-9]{2,21}|(?:95|96|100|101)[0-9]{2,7}|400[0-9]{7})");
 private static final Pattern CARRIER=Pattern.compile("(?:中国)?(?:联通|移动|电信|广电)|China\\s*(?:Unicom|Mobile|Telecom)",Pattern.CASE_INSENSITIVE);
 private static final Pattern APPLE=Pattern.compile("Apple(?:\\s*(?:ID|Store|Support|账户|账号|支持|服务|中国))?|苹果(?:公司|支持|服务|中国)?|iCloud|App Store",Pattern.CASE_INSENSITIVE);
 private static final Pattern HEADER=Pattern.compile("^\\s*(?:【([^】\\r\\n]{2,24})】|\\[([^\\]\\r\\n]{2,24})\\]|(Apple(?: ID)?|iCloud|苹果|中国联通|中国电信|中国移动|联通)\\s*:)",Pattern.CASE_INSENSITIVE);
 private static final Pattern APPLE_NOTICE=Pattern.compile("(?i)(?:你的|您的|此|该|your\\s+)?(?:Apple\\s*(?:ID|账户|账号|Account)|iCloud\\s*(?:账户|账号|储存空间|存储空间)).{0,25}(?:已|将|在|登录|登陆|停用|更新|恢复|变更|修改|锁定|升级|验证|用尽|不足|was |has |is )");
 private static final Pattern SERVICE_TONE=Pattern.compile("^(?:尊敬的.{0,12}(?:用户|客户|会员|先生|女士)|您的?联通(?:号|业务|套餐|账户)|中国(?:联通|移动|电信)提醒)");
 static int classify(TopicModel model,String number,String body,BrandIndex directory){
  int topic=TopicModel.classify(model,body);
  // Never flatten an OTP, delivery, financial alert or promotion into the sender's industry.
  if(topic!=0&&topic!=TopicModel.OTHER)return topic;
  String text=Normalizer.normalize(TopicModel.limit(body),Normalizer.Form.NFKC).replaceAll("\\p{Cf}","").trim();
  if(text.isEmpty())return TopicModel.OTHER;
  String from=number==null?"":number;
  BrandIndex.Entry entry=directory==null?null:directory.lookup(from,false);
  String brand=entry==null?"":entry.name;
  Matcher header=HEADER.matcher(text);
  String tag="";
  if(header.find())for(int i=1;i<=3;i++)if(header.group(i)!=null)tag=header.group(i).trim();
  if(CARRIER.matcher(brand).matches()||CARRIER.matcher(from).matches()||CARRIER.matcher(tag).lookingAt()
     ||from.equals("10010")||from.equals("10086")||from.equals("10000"))return 5;
  if(entry!=null||SERVICE.matcher(from).matches()||!tag.isEmpty()||APPLE.matcher(from).matches()
     ||APPLE_NOTICE.matcher(text).find()||SERVICE_TONE.matcher(text).find())return TopicModel.OTHER;
  return topic;
 }
}
