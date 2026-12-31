package cn.oneuiplus.sms;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.os.*;
import android.provider.Telephony;
import android.widget.*;
import java.util.*;

public final class Codes extends BroadcastReceiver {
 static final int ID=15;
 static final long WINDOW=60000L;
 static boolean unlocked(Context c){
  return !c.getSystemService(KeyguardManager.class).isDeviceLocked()&&!c.getSystemService(KeyguardManager.class).isKeyguardLocked();
 }
 static boolean liveAllowed(Context c){
  return Build.VERSION.SDK_INT>=36&&c.getSystemService(NotificationManager.class).canPostPromotedNotifications();
 }
 static void clip(Context c,String text){clip(c,text,"验证码");}
 static void clip(Context c,String text,String title){
  ClipData clip=ClipData.newPlainText(title,text);
  PersistableBundle flags=new PersistableBundle();flags.putBoolean("android.content.extra.IS_SENSITIVE",true);
  clip.getDescription().setExtras(flags);
  c.getSystemService(ClipboardManager.class).setPrimaryClip(clip);
  if(Build.VERSION.SDK_INT<33)Toast.makeText(c,title+"已复制",Toast.LENGTH_SHORT).show();
 }
 static void dismiss(Context c,String key){
  SharedPreferences p=Delivery.prefs(c);
  if(key==null||key.equals(p.getString("codeKey",""))){
   c.getSystemService(NotificationManager.class).cancel(ID);p.edit().remove("codeKey").apply();
  }
 }
 static void post(Context c,String key,String digits,boolean test,AiText.Hint hint){
  SharedPreferences p=Delivery.prefs(c);
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  if(!nm.areNotificationsEnabled())return;
  String channel="codes";
  nm.createNotificationChannel(new NotificationChannel(channel,"验证码助手",NotificationManager.IMPORTANCE_DEFAULT));
  boolean live=p.getBoolean("codeTimer",false)&&Build.VERSION.SDK_INT>=36;
  boolean show=live&&unlocked(c)&&p.getBoolean("codeDigits",false);
  long limit=SystemClock.elapsedRealtime()+WINDOW;
  String title=test?"验证码演示":"收到验证码";
  if(hint==AiText.Hint.CHECK&&AiEngine.enabled(c))title="待核实 · 请勿透露验证码";
  if(hint==AiText.Hint.FRAUD&&AiEngine.enabled(c))title="疑似诈骗 · 请勿透露验证码";
  Notification cover=new Notification.Builder(c,channel).setSmallIcon(R.drawable.bubble).setContentTitle("Dotlet").setContentText("收到新短信").build();
  PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,Home.class),PendingIntent.FLAG_IMMUTABLE);
  Intent event=new Intent(c,Codes.class).setAction("copy."+key+"."+limit).putExtra("key",key).putExtra("limit",limit);
  PendingIntent copy=PendingIntent.getBroadcast(c,0,event,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_ONE_SHOT);
  Notification.Action.Builder btn=new Notification.Action.Builder((android.graphics.drawable.Icon)null,"复制验证码",copy);
  if(Build.VERSION.SDK_INT>=31)btn.setAuthenticationRequired(true);
  Notification.Builder b=new Notification.Builder(c,channel).setSmallIcon(R.drawable.bubble)
    .setContentTitle(show?title+"  ·  "+digits:title).setContentText("解锁后可复制 · 快捷入口保留 1 分钟")
    .setContentIntent(open).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(cover)
    .setLocalOnly(true).setTimeoutAfter(WINDOW).addAction(btn.build());
  if(live){
   Bundle extras=new Bundle();extras.putBoolean("android.requestPromotedOngoing",true);
   b.setOngoing(true).setCategory(Notification.CATEGORY_STATUS).addExtras(extras)
    .setWhen(System.currentTimeMillis()+WINDOW).setUsesChronometer(true).setChronometerCountDown(true)
    .setShortCriticalText(show?digits:"验证码");
  }else b.setAutoCancel(true);
  p.edit().putString("codeKey",key).apply();
  nm.notify(ID,b.build());
 }
 @Override public void onReceive(Context c,Intent i){
  String key=i.getStringExtra("key");
  if(key==null||!key.equals(Delivery.prefs(c).getString("codeKey",""))||!unlocked(c)||i.getLongExtra("limit",0)<=SystemClock.elapsedRealtime())return;
  try{
   String code="";
   if(key.equals("example"))code="628315";
   else if(Delivery.active(c)&&!Delivery.prefs(c).contains(Features.binKey(key))){
    try(Cursor cur=c.getContentResolver().query(Telephony.Sms.CONTENT_URI,new String[]{"body"},"type=1 AND _id=? AND date=?",Scope.args(Collections.singletonList(key)),null)){
     if(cur!=null&&cur.moveToFirst())code=Features.code(cur.getString(0));
    }
   }
   if(!code.isEmpty())clip(c,code);
   dismiss(c,key);
  }catch(RuntimeException ex){Toast.makeText(c,"请在短信详情中复制",Toast.LENGTH_SHORT).show();}
 }
 static void options(Home h){
  LinearLayout stack=h.col();h.pad(stack,14,10);ScrollView wrap=new ScrollView(h);wrap.addView(stack);wrap.setBackgroundColor(h.BG);
  LinearLayout panel=h.glow.group(stack);
  LinearLayout heading=h.row();h.pad(heading,22,16);
  heading.addView(h.glow.new Brick(-1),h.d(25),h.d(25));h.gap(heading,10);
  h.flex(heading,h.txt("Dotlet 设置",20,h.INK,true));
  heading.addView(h.txt("0.10.0",13,h.SUB,true));
  AlertDialog dialog=new AlertDialog.Builder(h).setCustomTitle(heading).setView(wrap).setNegativeButton("默认应用",null).setPositiveButton("完成",null).create();
  LinearLayout shortcuts=h.row();panel.addView(shortcuts,-1,-2);
  h.flex(shortcuts,h.button("外观 · "+h.themeName(),h.ACCENT,h.TINT,()->{dialog.dismiss();h.chooseMode();}));
  h.gap(shortcuts,8);
  h.flex(shortcuts,h.button("关键词拦截",h.ACCENT,h.TINT,()->{dialog.dismiss();h.settings();}));
  h.gap(panel,8);
  panel.addView(h.button("号码白名单  ·  "+Delivery.rules(h).allow.size(),h.ACCENT,h.TINT,()->{dialog.dismiss();new AllowPanel(h).manage();}),-1,-2);
  Marks.toolbar(h,panel,dialog);
  panel=h.glow.group(stack);
  LinearLayout health=h.row();panel.addView(health,-1,-2);
  h.flex(health,h.txt("发送与接收",15,h.ACCENT,true));
  health.addView(h.button("短信服务自检  ›",h.ACCENT,h.TINT,()->{dialog.dismiss();new ServiceCheck(h).open();}));
  h.gap(panel,6);
  String info=h.demo?"演示两张 SIM 卡，不会发送。":String.join("\n",h.cards.labels.values());
  panel.addView(h.txt((info.isEmpty()?"未检测到可用卡":info)+"\n优先用最近来信的原卡回复，点输入框旁的卡片可切换。",14,h.SUB,false));
  if(!Cards.allowed(h)&&!h.demo){
   h.gap(panel,8);panel.addView(h.button("授权读取 SIM 卡状态",h.ACCENT,h.TINT,h.cards::request));
  }
  AiHints.options(h,h.glow.group(stack));
  h.people.options(h.glow.group(stack),dialog);
  h.media.options(h.glow.group(stack),dialog);
  panel=h.glow.group(stack);panel.addView(h.txt("验证码助手",15,h.ACCENT,true));
  panel.addView(h.txt("验证码可从通知或会话复制，取件码可从会话复制。只有点击复制才会写入剪贴板。",14,h.SUB,false));
  if(Build.VERSION.SDK_INT>=36){
   Switch timer=new Switch(h),digits=new Switch(h);
   timer.setText("实时窗 · 60 秒复制倒计时");digits.setText("在实时窗中显示数字");
   timer.setChecked(h.pref.getBoolean("codeTimer",false));digits.setChecked(h.pref.getBoolean("codeDigits",false));
   digits.setEnabled(timer.isChecked());
   for(Switch s:new Switch[]{timer,digits}){s.setTextColor(h.INK);s.setTextSize(15);panel.addView(s,-1,h.d(46));}
   panel.addView(h.txt("数字默认隐藏。开启后，解锁时收到的验证码可能被旁人、录屏或系统通知记录看到。倒计时仅表示快捷入口的展示时间。",13,h.SUB,false));
   timer.setOnCheckedChangeListener((v,on)->{h.edit().putBoolean("codeTimer",on).apply();digits.setEnabled(on);if(!on){digits.setChecked(false);dismiss(h,null);}});
   digits.setOnCheckedChangeListener((v,on)->{h.edit().putBoolean("codeDigits",on).apply();if(!on)dismiss(h,null);});
   h.gap(panel,8);panel.addView(h.button(liveAllowed(h)?"实时通知已获允许 · 系统设置":"开启系统实时通知",h.ACCENT,h.TINT,()->{
    try{h.startActivity(new Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS").putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,h.getPackageName()));}
    catch(RuntimeException ex){h.startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,h.getPackageName()));}
   }));
  }
  h.gap(panel,8);panel.addView(h.button("测试验证码提醒",h.ACCENT,h.FIELD,()->{
   if(!h.getSystemService(NotificationManager.class).areNotificationsEnabled()){
    if(Build.VERSION.SDK_INT>=33&&h.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)h.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},12);
    else h.toast("请先在系统设置允许短信通知");
    return;
   }
   post(h,"example","628315",true,AiText.Hint.NONE);h.toast("已请求测试提醒，请查看通知栏");
  }));
  h.gap(panel,12);
  panel.addView(h.button("关于模型与第三方声明",h.ACCENT,h.FIELD,()->Attribution.show(h)),-1,-2);
  dialog.show();
  dialog.getButton(-2).setOnClickListener(x->{dialog.dismiss();h.defaultApp();});
 }
}
