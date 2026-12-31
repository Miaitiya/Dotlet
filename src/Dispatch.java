package cn.oneuiplus.sms;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.provider.Telephony;
import android.telephony.SmsManager;
import android.widget.TextView;
import java.util.*;

final class Dispatch {
 static final long WAIT=5*60*1000L;
 static String reason(int code){
  switch(code){
   case SmsManager.RESULT_ERROR_RADIO_OFF:return "移动网络已关闭，请检查飞行模式";
   case SmsManager.RESULT_ERROR_NO_SERVICE:return "暂无移动网络服务";
   case SmsManager.RESULT_ERROR_LIMIT_EXCEEDED:return "已达到发送限制，请稍后再试";
   case SmsManager.RESULT_ERROR_SHORT_CODE_NOT_ALLOWED:
   case SmsManager.RESULT_ERROR_SHORT_CODE_NEVER_ALLOWED:return "系统不允许向此短号发送";
   case SmsManager.RESULT_ERROR_NULL_PDU:return "短信编码失败";
   case -2:return "未能提交，请检查短信权限";
   case -3:return "未能提交，请检查 SIM 卡状态";
   case 0:return "未收到详细原因";
   default:return "系统返回错误 "+code;
  }
 }
 static boolean uncertain(Home.Msg m){
  return (m.type==4||m.type==6)&&System.currentTimeMillis()-m.date>=WAIT;
 }
 static String state(Home h,Home.Msg m){
  if(m.mms!=null){String label=MmsTransfer.status(h,m.mms);return label.isEmpty()?(m.type==2?"已发送":m.type==5?"发送失败":"发送中"):label;}
  if(m.type==5){
   if(h.pref.getBoolean("retried:"+m.id,false))return "发送失败 · 已尝试重发";
   return "发送失败 · "+reason(h.pref.getInt("error:"+m.id,0));
  }
  if(m.type==2)return "已发送";
  return uncertain(m)?"超过 5 分钟未确认 · 请勿重复发送":m.type==6?"排队中":"发送中";
 }
 static void timeout(Home h,Home.Msg m,TextView caption,String prefix){
  if(m.mms!=null||(m.type!=4&&m.type!=6)||uncertain(m))return;
  Runnable update=()->caption.setText(prefix+state(h,m));
  caption.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener(){
   public void onViewAttachedToWindow(android.view.View v){
    v.postDelayed(update,Math.max(1,Math.min(WAIT,m.date+WAIT-System.currentTimeMillis()+100)));
   }
   public void onViewDetachedFromWindow(android.view.View v){v.removeCallbacks(update);}
  });
 }
 static boolean retryable(Home h,Home.Msg m){
  return m.mms==null&&!h.demo&&m.type==5&&!m.trash&&!h.pref.contains(Features.binKey(m.id))
     &&!h.pref.getBoolean("retried:"+m.id,false)&&m.n.matches("[+]?[0-9]{3,15}");
 }
 static void retry(Home h,Home.Msg m){
  if(!retryable(h,m)||!Delivery.active(h)){h.toast("这条短信当前无法重发");return;}
  h.cards.refresh();
  if(h.cards.labels.containsKey(m.sub))confirm(h,m,m.sub);
  else choose(h,m);
 }
 static void choose(Home h,Home.Msg m){
  h.cards.refresh();
  ArrayList<Integer> ids=new ArrayList<>(h.cards.labels.keySet());
  if(ids.isEmpty()){h.toast("没有可用的发送卡，请检查 SIM 卡和权限");return;}
  new AlertDialog.Builder(h).setTitle("选择重发使用的 SIM 卡")
   .setItems(h.cards.labels.values().toArray(new String[0]),(d,i)->confirm(h,m,ids.get(i)))
   .setNegativeButton("取消",null).show();
 }
 static boolean sameFailed(Home h,Home.Msg m){
  try(Cursor c=h.getContentResolver().query(Telephony.Sms.CONTENT_URI,
      new String[]{"address","body"},"type=5 AND _id=? AND date=?",m.id.split("_"),null)){
   return c!=null&&c.moveToFirst()&&m.n.equals(Rules.address(c.getString(0)))&&m.body.equals(c.getString(1));
  }catch(RuntimeException e){return false;}
 }
 static void confirm(Home h,Home.Msg m,int id){
  String preview=m.body.length()>100?m.body.substring(0,100)+"…":m.body;
  new AlertDialog.Builder(h).setTitle("重新发送给 "+m.n+"？")
   .setMessage(preview+"\n\n使用 "+h.cards.labels.get(id)+"，可能产生费用。长短信可能已有部分送达，重发会再次发送整条内容。")
   .setNeutralButton("换卡",(d,i)->choose(h,m)).setNegativeButton("取消",null)
   .setPositiveButton("确认重发",(d,i)->{
    if(!retryable(h,m)||!Delivery.active(h)||!sameFailed(h,m)){h.toast("短信状态已变化，未重发");return;}
    try{
     Delivery.send(h,m.n,m.body,id);
     h.edit().putBoolean("retried:"+m.id,true).apply();h.load();
    }catch(RuntimeException e){h.toast("未能重发，请检查 SIM 卡、权限或长度");h.load();}
   }).show();
 }
}
