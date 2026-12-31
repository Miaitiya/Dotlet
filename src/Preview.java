package cn.oneuiplus.sms;

import android.app.*;
import android.content.*;
import android.widget.*;

final class Preview {
 static final int UNLOCKED=0, ALWAYS=1, NEVER=2;
 static final String KEY="notificationPreview";
 static final String[] labels={"仅解锁后显示正文","始终显示正文","始终隐藏正文"};
 static int mode(Context c){
  int v=Delivery.prefs(c).getInt(KEY,UNLOCKED);
  return v>=0&&v<labels.length?v:UNLOCKED;
 }
 static String text(Context c,String body,String fallback){
  if(mode(c)==NEVER||body==null||body.trim().isEmpty())return fallback;
  return body.substring(0,Math.min(350,body.length())).replace('\n',' ').replace('\r',' ');
 }
 static void apply(Context c,Notification.Builder b,Notification cover){
  int mode=mode(c);
  // SECRET keeps existing previews off a secure keyguard even when its global policy allows sensitive text.
  b.setVisibility(mode==ALWAYS?Notification.VISIBILITY_PUBLIC:mode==NEVER?Notification.VISIBILITY_PRIVATE:Notification.VISIBILITY_SECRET);
  if(mode!=ALWAYS)b.setPublicVersion(cover);
 }
 static void options(Home h,LinearLayout panel){
  h.gap(panel,6);
  TextView button=h.button("通知预览  ·  "+labels[mode(h)],h.ACCENT,h.TINT,()->{});
  panel.addView(button,-1,-2);
  button.setOnClickListener(v->new AlertDialog.Builder(h).setTitle("普通短信与彩信预览")
    .setSingleChoiceItems(labels,mode(h),(d,i)->{
     if(i!=mode(h)){
      h.edit().putInt(KEY,i).remove("snippet").apply();
      Alerts.clear(h);MmsStore.clearAlerts(h);
      button.setText("通知预览  ·  "+labels[i]);h.toast("已更新。新来信会按此设置提醒");
     }
     d.dismiss();
    }).setNegativeButton("取消",null).show());
  h.gap(panel,6);panel.addView(h.txt("仅解锁后显示时，安全锁屏可能隐藏整条通知。始终显示可能在锁屏或共享屏幕时露出正文。验证码数字由下方助手单独控制。",13,h.SUB,false));
 }
}
