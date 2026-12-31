package cn.oneuiplus.sms;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.os.*;
import android.provider.Telephony;
import android.service.notification.StatusBarNotification;
import java.util.*;
import java.util.concurrent.*;

public final class QuickReply extends BroadcastReceiver {
 static final String PREFIX="cn.oneuiplus.sms.REPLY.",INPUT="response";
 private static final ExecutorService queue=Executors.newSingleThreadExecutor();

 static void add(Context c,Notification.Builder b,String token,String number,String id,int sub,AiText.Hint hint){
  if(!number.matches("[+]?[0-9]{7,15}")||!Features.valid(sub)||hint!=AiText.Hint.NONE)return;
  String label=Cards.active(c).get(sub);
  if(label==null)return;
  String card=label.split("  ·  ")[0];
  Intent event=new Intent(c,QuickReply.class).setAction(PREFIX+token)
    .putExtra("source",id).putExtra("card",sub).putExtra("number",number);
  // Android fills the RemoteInput clip. Recipient, subscription and active token are bound in advance.
  int flags=PendingIntent.FLAG_ONE_SHOT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);
  PendingIntent reply=PendingIntent.getBroadcast(c,0,event,flags);
  RemoteInput input=new RemoteInput.Builder(INPUT).setLabel("回复 "+number+" · "+card)
    .setAllowFreeFormInput(true).build();
  Notification.Action.Builder action=new Notification.Action.Builder((android.graphics.drawable.Icon)null,
    "回复 · "+card,reply).addRemoteInput(input).setAllowGeneratedReplies(false)
    .setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY);
  if(Build.VERSION.SDK_INT>=31)action.setAuthenticationRequired(true);
  b.addAction(action.build());
 }

 static boolean live(Context c,Intent event){
  String id=event.getStringExtra("source"),n=event.getStringExtra("number");
  if(id==null||n==null||!Delivery.active(c)||!Codes.unlocked(c))return false;
  for(StatusBarNotification s:c.getSystemService(NotificationManager.class).getActiveNotifications()){
   if(!Alerts.ours(s)||!Alerts.tag(n).equals(s.getTag()))continue;
   Notification notification=s.getNotification();
   String[] ids=Alerts.keys(notification);
   String token=notification.extras.getString(Alerts.TOKEN);
   return token!=null&&(PREFIX+token).equals(event.getAction())&&ids.length>0&&id.equals(ids[ids.length-1]);
  }
  return false;
 }
 static boolean send(Context c,Intent event,String text,DailyAlarm.Sender sender){
  if(text.trim().isEmpty()||!live(c,event))return false;
  String id=event.getStringExtra("source"),n=event.getStringExtra("number");
  int sub=event.getIntExtra("card",-1);
  SharedPreferences p=Delivery.prefs(c);
  if(!Features.valid(sub)||!Cards.active(c).containsKey(sub)||!id.matches("[0-9]+_[0-9]+")
    ||p.contains(Features.binKey(id))||p.getBoolean("box:"+id,false)||p.contains(AiMode.key(id)))return false;
  try(Cursor cursor=c.getContentResolver().query(Telephony.Sms.CONTENT_URI,new String[]{"address","body","sub_id"},
    "type=1 AND read=0 AND _id=? AND date=?",id.split("_"),null)){
   if(cursor==null||!cursor.moveToFirst()||cursor.isNull(2)||cursor.getInt(2)!=sub||
      !n.equals(Rules.address(cursor.getString(0)))||Delivery.rules(c).check(n,cursor.getString(1)).filtered())return false;
  }
  if(!live(c,event))return false;
  sender.send(c,n,text,sub);
  try{
   ContentValues state=new ContentValues();state.put("read",1);state.put("seen",1);
   c.getContentResolver().update(Telephony.Sms.CONTENT_URI,state,"type=1 AND _id=? AND date=?",id.split("_"));
  }catch(RuntimeException ignored){}
  try{Alerts.remove(c,Collections.singletonList(id));}catch(RuntimeException ignored){}
  Delivery.changed(c);
  return true;
 }
 @Override public void onReceive(Context c,Intent event){
  Bundle results=RemoteInput.getResultsFromIntent(event);
  if(results==null||results.getCharSequence(INPUT)==null)return;
  String text=results.getCharSequence(INPUT).toString();
  PendingResult pending=goAsync();Context app=c.getApplicationContext();
  queue.execute(()->{
   try{
    if(!send(app,event,text,Delivery::send))Delivery.notify(app,"快捷回复未发送，请解锁并在会话中检查号码和原卡",17);
   }catch(RuntimeException ex){Delivery.notify(app,"快捷回复未完成，请先查看会话发送状态",17);}
   finally{pending.finish();}
  });
 }
}
