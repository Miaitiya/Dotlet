package cn.oneuiplus.sms;

import android.app.*;
import android.content.*;
import android.os.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;

public final class DailyAlarm extends BroadcastReceiver {
 static final String PREFIX="cn.oneuiplus.sms.SCHEDULE.";
 static final ExecutorService jobs=Executors.newSingleThreadExecutor();
 interface Sender {void send(Context c,String n,String body,int sub);}
 static SharedPreferences store(Context c){return c.getSharedPreferences("outbox",0);}
 static final class Item {
  final String id,n,body,card;
  final long at;
  final int sub;
  String status="";
  Item(String n,String body,int sub,String card,long at){
   id=UUID.randomUUID().toString();this.n=n;this.body=body;this.sub=sub;this.card=card;this.at=at;
  }
  Item(String key,String value) throws JSONException {
   JSONObject j=new JSONObject(value);
   id=key;n=j.getString("n");body=j.getString("body");sub=j.getInt("sub");at=j.getLong("at");
   card=j.getString("card");status=j.getString("status");
  }
  String encoded(){
   try{return new JSONObject().put("n",n).put("body",body).put("sub",sub)
     .put("card",card).put("at",at).put("status",status).toString();}
   catch(JSONException e){throw new IllegalStateException(e);}
  }
 }
 static Item get(Context c,String id){
  String value=store(c).getString(id,null);if(value==null)return null;
  try{return new Item(id,value);}catch(JSONException e){return null;}
 }
 static List<Item> list(Context c){
  List<Item> items=new ArrayList<>();
  for(String id:store(c).getAll().keySet()){
   Item item=get(c,id);if(item!=null)items.add(item);
  }
  items.sort(Comparator.comparingLong(m->m.at));return items;
 }
 static PendingIntent intent(Context c,String action){
  return PendingIntent.getBroadcast(c,0,new Intent(c,DailyAlarm.class).setAction(action),PendingIntent.FLAG_IMMUTABLE);
 }
 static boolean exact(Context c){
  return Build.VERSION.SDK_INT<31||c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
 }
 private static void arm(Context c,Item m){
  AlarmManager alarm=c.getSystemService(AlarmManager.class);
  PendingIntent pi=intent(c,PREFIX+m.id);
  if(exact(c)){
   try{alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,m.at,pi);return;}
   catch(SecurityException ignored){}
  }
  alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,m.at,pi);
 }
 static synchronized boolean add(Context c,Item item){
  if(!Delivery.active(c)||item.at<=System.currentTimeMillis()||!Cards.active(c).containsKey(item.sub)
      ||item.body.trim().isEmpty()||!item.n.matches("[+]?[0-9]{3,15}"))return false;
  SharedPreferences p=store(c);
  if(p.contains(item.id))return false;
  if(!p.edit().putString(item.id,item.encoded()).commit()){p.edit().remove(item.id).apply();return false;}
  try{arm(c,item);return true;}
  catch(RuntimeException e){p.edit().remove(item.id).commit();return false;}
 }
 static synchronized boolean cancel(Context c,Item item){
  Item current=get(c,item.id);
  if(current==null||!current.status.equals(item.status))return false;
  c.getSystemService(AlarmManager.class).cancel(intent(c,PREFIX+item.id));
  return store(c).edit().remove(item.id).commit();
 }
 static void stop(Context c,Item m,String reason){
  m.status=reason;
  store(c).edit().putString(m.id,m.encoded()).commit();
 }
 // Claim durably before handing a message to Android. Never auto-retry an ambiguous submission.
 static synchronized void dispatch(Context c,String id,long now,Sender sender){
  Item m=get(c,id);
  if(m==null||!m.status.isEmpty())return;
  if(now<m.at){arm(c,m);return;}
  if(!Delivery.active(c)){stop(c,m,"默认短信应用已更换");return;}
  if(now-m.at>900000L){stop(c,m,"已超过计划时间 15 分钟");}
  else if(!Cards.active(c).containsKey(m.sub)){stop(c,m,"原 SIM 卡不可用");}
  else{
   m.status="提交状态未确认，请先查看会话";
   if(!store(c).edit().putString(id,m.encoded()).commit())return;
   try{
    sender.send(c,m.n,m.body,m.sub);
    store(c).edit().remove(id).commit();
    Delivery.changed(c);return;
   }catch(RuntimeException e){stop(c,m,"提交未完成，请先查看会话");}
  }
  Delivery.changed(c);Delivery.notify(c,"定时短信未确认发送，请在设置中查看",18);
 }
 static synchronized void roleLost(Context c){
  for(Item item:list(c))if(item.status.isEmpty()){
   stop(c,item,"默认短信应用已更换");
   c.getSystemService(AlarmManager.class).cancel(intent(c,PREFIX+item.id));
  }
  Cleanup.disable(c);
 }
 static synchronized void restore(Context c){
  if(!Delivery.active(c)){roleLost(c);return;}
  for(Item m:list(c))if(m.status.isEmpty()){
   if(m.at<=System.currentTimeMillis())dispatch(c,m.id,System.currentTimeMillis(),Delivery::send);
   else arm(c,m);
  }
  Cleanup.arm(c);
 }
 static void restoreAsync(Context c){
  Context app=c.getApplicationContext();
  jobs.execute(()->restore(app));
 }
 @Override public void onReceive(Context c,Intent i){
  String action=i.getAction();if(action==null)return;
  Context app=c.getApplicationContext();PendingResult pending=goAsync();
  jobs.execute(()->{
   try{
    if(action.startsWith(PREFIX))dispatch(app,action.substring(PREFIX.length()),System.currentTimeMillis(),Delivery::send);
    else restore(app);
   }catch(RuntimeException e){Delivery.notify(app,"后台任务未完成，请查看 Dotlet 设置",18);}
   finally{pending.finish();}
  });
 }
}
