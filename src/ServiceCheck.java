package cn.oneuiplus.sms;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;
import static cn.oneuiplus.sms.Home.*;

final class ServiceCheck {
 final Home h;
 final AlertDialog dialog;
 final LinearLayout stack;
 int generation;
 ServiceCheck(Home home){
  h=home;
  stack=h.col();h.pad(stack,14,12);
  ScrollView wrap=new ScrollView(h);wrap.addView(stack);wrap.setBackgroundColor(h.BG);
  dialog=new AlertDialog.Builder(h).setTitle("短信服务自检").setView(wrap).setNegativeButton("关闭",null)
   .setPositiveButton("重新检查",null).create();
 }
 void open(){
  dialog.show();dialog.getButton(-1).setOnClickListener(v->refresh());
  refresh();
 }
 void launch(Intent i){
  try{h.startActivity(i);dialog.dismiss();}
  catch(RuntimeException e){h.toast("请在系统设置中找到 Dotlet");}
 }
 void settings(){launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+h.getPackageName())));}
 boolean granted(String perm){return h.checkSelfPermission("android.permission."+perm)==0;}
 LinearLayout group(String name){
  LinearLayout g=h.glow.group(stack);g.addView(h.txt(name,14,h.ACCENT,true));h.gap(g,5);return g;
 }
 void row(LinearLayout g,String label,String state,boolean issue,Runnable action){
  LinearLayout r=h.row();r.setMinimumHeight(h.d(43));h.pad(r,0,5);
  g.addView(r,F,W);h.flex(r,h.txt(label,15,h.INK,false));h.gap(r,6);
  TextView t=h.txt(state+(action==null?"":"   ›"),14,issue?h.RED:h.SUB,issue);
  t.setMaxWidth(h.d(150));r.addView(t);
  if(action!=null){r.setBackground(h.shape(h.SURFACE,8));r.setOnClickListener(v->action.run());}
 }
 void channel(LinearLayout panel,String id,String name,NotificationManager nm){
  NotificationChannel ch=nm.getNotificationChannel(id);
  boolean off=!nm.areNotificationsEnabled()||ch!=null&&ch.getImportance()==NotificationManager.IMPORTANCE_NONE;
  String status=off?"已关闭":ch==null?"尚未创建":ch.getImportance()<NotificationManager.IMPORTANCE_DEFAULT?"低优先级":"已开启";
  row(panel,name,status,off,()->{
   Intent i=new Intent(ch==null||!nm.areNotificationsEnabled()?Settings.ACTION_APP_NOTIFICATION_SETTINGS:Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS);
   i.putExtra(Settings.EXTRA_APP_PACKAGE,h.getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID,id);launch(i);
  });
 }
 void refresh(){
  int seq=++generation;
  if(!dialog.isShowing())return;
  stack.removeAllViews();
  boolean role=Delivery.active(h);
  LinearLayout core=group("收发与保存");
  row(core,"默认短信应用",role?"Dotlet":"未设置",!role,()->{dialog.dismiss();h.defaultApp();});
  boolean receive=granted("READ_SMS")&&granted("RECEIVE_SMS"),send=granted("SEND_SMS");
  row(core,"读取与接收",receive?"已授权":"缺少权限",!receive,this::settings);
  row(core,"发送短信",send?"已授权":"缺少权限",!send,this::settings);
  Map<Integer,String> cards=Cards.active(h);
  String sims=Cards.allowed(h)?cards.size()+" 张可用":"未授权识别";
  row(core,"SIM 卡",sims,Cards.allowed(h)&&cards.isEmpty(),Cards.allowed(h)?null:this::settings);
  LinearLayout pending=h.col();core.addView(pending,F,W);
  pending.addView(h.txt("正在检查待保存来信…",14,h.SUB,false));
  LinearLayout notices=group("通知");
  NotificationManager nm=h.getSystemService(NotificationManager.class);
  boolean on=nm.areNotificationsEnabled();
  row(notices,"应用通知",on?"已允许":"已关闭",!on,()->launch(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,h.getPackageName())));
  channel(notices,"incoming","普通短信",nm);
  channel(notices,"codes","验证码助手",nm);
  channel(notices,"mms","彩信",nm);
  LinearLayout extras=group("其他功能");
  boolean exact=DailyAlarm.exact(h);
  row(extras,"定时发送",exact?"允许精确闹钟":"可能延迟",false,exact?null:()->launch(new Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM",Uri.parse("package:"+h.getPackageName()))));
  LinearLayout model=h.col();extras.addView(model,F,W);
  row(model,"本地 AI",AiEngine.enabled(h)?"正在检测…":"已关闭",false,null);
  row(extras,"彩信下载",h.pref.getBoolean(MmsTransfer.AUTO,false)?"自动":"手动",false,null);
  row(extras,"RCS","暂不支持",false,null);
  stack.addView(h.txt("仅检查本机状态。AI 使用内置样本，不读取会话，不发送测试短信。实际收发仍取决于运营商和网络。",13,h.SUB,false));
  InboxGuard.repair.execute(()->{
   int count=InboxGuard.count(h);
   h.runOnUiThread(()->{
    if(!dialog.isShowing()||h.isDestroyed()||generation!=seq)return;
    pending.removeAllViews();
    row(pending,"待保存来信",count<0?"检查失败":count==0?"无":count+" 条",count!=0,null);
    if(count>0&&role){
     TextView b=h.button("立即重试保存",h.ACCENT,h.TINT,()->{pending.removeAllViews();pending.addView(h.txt("正在补存…",14,h.SUB,false));
      InboxGuard.retry(h,()->h.runOnUiThread(()->{if(!h.isDestroyed()&&generation==seq)refresh();}));});
     pending.addView(b,F,W);
    }
   });
  });
  if(AiEngine.enabled(h))h.io.execute(()->{
   boolean success;
   try{AiEngine.history(h,"今天回来一起吃饭");success=true;}catch(RuntimeException|LinkageError ex){success=false;}
   final boolean ok=success;
   h.runOnUiThread(()->{
    if(!dialog.isShowing()||h.isDestroyed()||generation!=seq)return;
    model.removeAllViews();row(model,"本地 AI",ok?"样本检测通过":"暂用规则",!ok,null);
   });
  });
 }
}
