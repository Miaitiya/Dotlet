package cn.oneuiplus.sms;
import static cn.oneuiplus.sms.AiText.Hint;
public class HintPolicyTest {
 static void check(Hint model,Hint want,String text){
    if(HintPolicy.review(model,text)!=want) throw new AssertionError(text);
 }
 public static void main(String[] args){
    check(Hint.FRAUD,Hint.AD,"【游戏】赛季夜市开启，限量武器皮肤热销，预约领限定卡面。拒收请回复R");
    check(Hint.FRAUD,Hint.AD,"【商场】新春大促，会员专享特价，退订回 T");
    check(Hint.FRAUD,Hint.AD,"您的贷款额度已到账，立即点击领取，退订回T");
    check(Hint.FRAUD,Hint.CHECK,"【银行】我们从不以退款为由索取您的验证码");
    check(Hint.FRAUD,Hint.CHECK,"具体详情请查阅客户服务通知");
    check(Hint.FRAUD,Hint.FRAUD,"优惠即将到期，客服要求共享 屏幕以退款。退订回T");
    check(Hint.FRAUD,Hint.FRAUD,"拒收回R，需将验证码告诉客服才能领取专享好礼");
    check(Hint.FRAUD,Hint.FRAUD,"【会员】点击网站提交银行卡号和密码，优惠券免费领");
    check(Hint.FRAUD,Hint.FRAUD,"退订请先转账验证身份");
    check(Hint.NONE,Hint.NONE,"您领取的优惠券已核销。");
    check(Hint.AD,Hint.AD,"【店铺】今晚满减，限时领券。");
    check(Hint.FRAUD,Hint.CHECK,"退订回T");
    check(Hint.FRAUD,Hint.CHECK,"限时免息优惠，添加客服微信，退订回T");
    check(Hint.FRAUD,Hint.FRAUD,"验证码请勿告知他人。如需取消请把验证码发送给客服，退订回T。");
    System.out.println("14 hint policy checks passed");
 }
}
