package cn.oneuiplus.sms;
public class PickupTest {
 static int count;
 static void test(String text,String expected){
  if(!expected.equals(Features.pickup(text)))throw new AssertionError(text);
  count++;
 }
 public static void main(String[] args){
  test("【顺丰】请凭取件码 6-18-02 领取。","6-18-02");
  test("提货码：Ａ２７６","A276");
  test("取货码为【001582】请勿转发","001582");
  test("取餐码 B029","B029");
  test("取件码 001-07，取件码001-07","001-07");
  test("取件码 2026-12-28 失效","");
  test(null,"");test("订单 123456，致电 13800138000","");
  test("验证码 683522，5 分钟有效","");test("取件码 13800138000","");
  test("取件码 1234、5678","");test("取件码 1234，取件码 1567","");
  test("取件码 1234-","");test("取件码 138-0013-8000","");
  test("取件码 30分钟后失效","");test("取件码 1234.00元","");
  test("取件码 EXPIRED","");test("取件码 1234 5678","");
  System.out.println("Pickup OK "+count);
 }
}
