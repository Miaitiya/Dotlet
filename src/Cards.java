package cn.oneuiplus.sms;
import android.app.*;
import android.content.*;
import android.os.Build;
import android.telephony.*;
import android.widget.*;
import java.util.*;

final class Cards {
 final Home h;
 final Map<String,Integer> chosen=new HashMap<>();
 final LinkedHashMap<Integer,String> labels=new LinkedHashMap<>();
 int fallback=-1;
 Cards(Home home){h=home;}
 static boolean allowed(Context c){return c.checkSelfPermission("android.permission.READ_PHONE_STATE")==0;}
 static int system(){
  try{int id=SubscriptionManager.getDefaultSmsSubscriptionId();return Features.valid(id)?id:-1;}
  catch(RuntimeException ex){return -1;}
 }
 static LinkedHashMap<Integer,String> active(Context c){
  LinkedHashMap<Integer,String> out=new LinkedHashMap<>();
  if(allowed(c)){
   try{
    List<SubscriptionInfo> list=c.getSystemService(SubscriptionManager.class).getActiveSubscriptionInfoList();
    if(list!=null)for(SubscriptionInfo info:list){
     int id=info.getSubscriptionId(),slot=info.getSimSlotIndex();
     if(Features.valid(id)&&slot>=0)out.put(id,"SIM "+(slot+1)+"  ·  "+info.getDisplayName());
    }
   }catch(RuntimeException ignored){}
  }else{
   int id=system();if(id>=0)out.put(id,"系统默认卡");
  }
  return out;
 }
 void refresh(){
  labels.clear();fallback=system();
  if(h.demo){labels.put(101,"SIM 1  ·  演示卡一");labels.put(102,"SIM 2  ·  演示卡二");fallback=101;}
  else labels.putAll(active(h));
 }
 String tag(int sub){
  if(!Features.valid(sub))return "";
  String name=labels.get(sub);
  return name==null?(allowed(h)?"原卡不可用":"未识别卡"):name.split("  ·  ")[0];
 }
 int received(String n){
  for(Home.Msg m:h.messages)if(n.equals(m.n)&&m.type==1&&!m.trash&&!m.junk)return m.sub;
  return -1;
 }
 int route(String number){
  return Features.route(new ArrayList<>(labels.keySet()),chosen.get(number),received(number),fallback);
 }
 void request(){
  if(allowed(h)){refresh();h.draw();return;}
  if(h.pref.getBoolean("simAsked",false)&&!h.shouldShowRequestPermissionRationale("android.permission.READ_PHONE_STATE")){
   h.startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+h.getPackageName())));return;
  }
  h.edit().putBoolean("simAsked",true).apply();
  h.requestPermissions(new String[]{"android.permission.READ_PHONE_STATE"},25);
 }
 void select(String n){
  refresh();
  ArrayList<String> names=new ArrayList<>();ArrayList<Integer> keys=new ArrayList<>();
  int recent=received(n),selected=route(n);
  for(int id:labels.keySet()){
   String suffix=(id==recent?"   原卡":"")+(id==fallback?"   默认":"");
   names.add(labels.get(id)+suffix);keys.add(id);
  }
  if(!h.demo&&!allowed(h)){names.add("授权识别双卡");keys.add(-2);}
  if(keys.isEmpty()){h.toast("没有检测到可用 SIM 卡，请检查系统设置");return;}
  new AlertDialog.Builder(h).setTitle("选择本次发送卡").setSingleChoiceItems(names.toArray(new String[0]),keys.indexOf(selected),(d,i)->{
   d.dismiss();int id=keys.get(i);
   if(id==-2){request();return;}
   chosen.put(n,id);h.draw();
  }).setNeutralButton("跟随原卡",(d,i)->{chosen.remove(n);h.draw();}).setNegativeButton("取消",null).show();
 }
 void composer(LinearLayout row){
  int id=route(h.current);
  TextView b=h.button(id<0?"选卡":tag(id),h.ACCENT,h.TINT,()->select(h.current));
  b.setTextSize(13);h.pad(b,9,6);b.setContentDescription("选择发送卡 · "+(id<0?"未选择":labels.get(id)));row.addView(b);h.gap(row,7);
 }
 static SmsManager manager(Context c,int sub){
  if(!Features.valid(sub)||!active(c).containsKey(sub))throw new IllegalStateException("SIM unavailable");
  if(Build.VERSION.SDK_INT>=31)return c.getSystemService(SmsManager.class).createForSubscriptionId(sub);
  return SmsManager.getSmsManagerForSubscriptionId(sub);
 }
 static int source(Intent i){
  int id=i.getIntExtra(SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX,-1);
  if(!Features.valid(id))id=i.getIntExtra("subscription",-1);
  return Features.valid(id)?id:-1;
 }
}
