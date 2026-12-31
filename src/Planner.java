package cn.oneuiplus.sms;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import static cn.oneuiplus.sms.Home.*;

final class Planner {
 static String when(long at){
  return new SimpleDateFormat("yyyy 年 M 月 d 日  HH:mm",Locale.CHINA).format(new Date(at));
 }
 static void start(Home h){
  if(h.demo||!Delivery.active(h)){h.toast("演示模式不安排真实发送");return;}
  if(h.draft==null||h.draft.getText().toString().trim().isEmpty()){
   h.toast("请先在会话中输入短信，长按发送按钮可定时");return;
  }
  String number=h.current,body=h.draft.getText().toString();
  h.cards.refresh();int sub=h.cards.route(number);
  if(sub<0){h.cards.select(number);return;}
  String card=h.cards.labels.get(sub);
  int count;
  try{count=Cards.manager(h,sub).divideMessage(body).size();}
  catch(RuntimeException e){h.toast("请先确认发送卡");return;}
  if(count>10){h.toast("短信超过 10 段，请缩短内容");return;}
  Calendar time=Calendar.getInstance();time.add(Calendar.MINUTE,10);
  DatePickerDialog date=new DatePickerDialog(h,(view,y,m,d)->{
   time.set(y,m,d);
   new TimePickerDialog(h,(clock,hour,minute)->{
    time.set(Calendar.HOUR_OF_DAY,hour);time.set(Calendar.MINUTE,minute);
    time.set(Calendar.SECOND,0);time.set(Calendar.MILLISECOND,0);
    if(time.getTimeInMillis()<=System.currentTimeMillis()){h.toast("请选择将来的时间");return;}
    confirm(h,new DailyAlarm.Item(number,body,sub,card,time.getTimeInMillis()),count);
   },time.get(Calendar.HOUR_OF_DAY),time.get(Calendar.MINUTE),true).show();
  },time.get(Calendar.YEAR),time.get(Calendar.MONTH),time.get(Calendar.DAY_OF_MONTH));
  date.getDatePicker().setMinDate(System.currentTimeMillis());date.show();
 }
 static void confirm(Home h,DailyAlarm.Item item,int count){
  new AlertDialog.Builder(h).setTitle("定时发送给 "+item.n+"？")
    .setMessage(when(item.at)+"\n"+item.card+" · "+count+" 段\n\n"+item.body+
     "\n\n到时将自动发送，可能产生短信费用。"+(DailyAlarm.exact(h)?"":"未开启精确闹钟，系统可能延后执行。")+
     "超过 15 分钟或原卡不可用时停止发送。可在设置中取消。")
    .setNegativeButton("取消",null).setPositiveButton("确认定时",(d,i)->{
     try{
      if(h.demo||!DailyAlarm.add(h,item)){h.toast("未能创建，请核对时间及原卡");return;}
      if(item.body.equals(h.drafts.get(item.n))){
       h.drafts.save(item.n,"");
       if(h.draft!=null&&item.n.equals(h.current))h.draft.setText("");
      }
      h.cards.chosen.remove(item.n);h.draw();h.toast("已定时 · "+when(item.at));
     }catch(RuntimeException e){h.toast("未能安排定时发送");}
    }).show();
 }
 static void summary(Home h,LinearLayout right){
  if(h.demo||DailyAlarm.store(h).getAll().isEmpty())return;
  int pending=0,stopped=0;
  for(DailyAlarm.Item m:DailyAlarm.list(h))if(m.n.equals(h.current)){
   if(m.status.isEmpty())pending++;else stopped++;
  }
  if(pending+stopped==0)return;
  String text=(pending>0?"待定时发送 "+pending+" 条":"")+(pending>0&&stopped>0?"  ·  ":"")+(stopped>0?"需核对 "+stopped+" 条":"");
  TextView button=h.button(text+"   ›",stopped>0?h.RED:h.ACCENT,stopped>0?h.WARN:h.TINT,()->manage(h));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(F,W);lp.setMargins(h.d(14),0,h.d(14),0);right.addView(button,lp);
 }
 static void manage(Home h){
  ScrollView wrap=new ScrollView(h);LinearLayout panel=h.col();wrap.addView(panel);h.pad(panel,18,12);
  AlertDialog dialog=new AlertDialog.Builder(h).setTitle("定时发送").setView(wrap).setNegativeButton("关闭",null).create();
  panel.addView(h.txt("在会话中输入内容，长按发送按钮选择日期和时间。仅使用确认时的 SIM 卡，超时 15 分钟不补发。",14,h.SUB,false));
  if(!DailyAlarm.exact(h)&&Build.VERSION.SDK_INT>=31){
   h.gap(panel,10);
   panel.addView(h.button("允许精确闹钟，减少延迟",h.ACCENT,h.TINT,()->{
    try{h.startActivity(new Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM",Uri.parse("package:"+h.getPackageName())));dialog.dismiss();}
    catch(RuntimeException e){h.toast("系统不支持此设置");}
   }));
  }
  List<DailyAlarm.Item> items=DailyAlarm.list(h);
  if(items.isEmpty()){h.gap(panel,16);panel.addView(h.txt("暂无定时短信",15,h.SUB,false));}
  for(DailyAlarm.Item item:items){
   boolean queued=item.status.isEmpty();h.gap(panel,12);
   LinearLayout card=h.col();h.pad(card,14,12);card.setBackground(h.shape(h.FIELD,17));panel.addView(card,F,W);
   card.addView(h.txt(when(item.at),16,h.INK,true));h.gap(card,4);
   card.addView(h.txt(item.n+" · "+item.card,13,h.SUB,false));h.gap(card,8);
   card.addView(h.txt(item.body,15,h.INK,false));h.gap(card,8);
   if(!queued)card.addView(h.txt(item.status,14,h.RED,true));
   card.addView(h.button(queued?"取消定时":"移除记录",h.RED,h.WARN,()->{
    new AlertDialog.Builder(h).setTitle(queued?"取消这条定时短信？":"移除这条任务记录？")
     .setMessage(when(item.at)+" · "+item.n+"\n仅移除任务，已提交的短信无法撤回。")
     .setNegativeButton("返回",null).setPositiveButton("确认",(d,i)->{
      h.toast(DailyAlarm.cancel(h,item)?"已移除":"任务状态已改变");dialog.dismiss();h.draw();manage(h);
     }).show();
   }));
  }
  dialog.show();
 }
}
