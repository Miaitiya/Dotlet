package cn.oneuiplus.sms;
import android.app.AlertDialog;
import android.widget.*;
import static cn.oneuiplus.sms.Home.*;

final class Marks {
 static String star(String id){return "favorite:"+id;}
 static String lock(String id){return "protected:"+id;}
 static boolean saved(Home h,Home.Msg m){return h.pref.getBoolean(star(m.id),false);}
 static String badges(Home h,Home.Msg m){
  return (saved(h,m)?"  ·  ★ 收藏":"")+(m.locked?"  ·  锁定":"");
 }
 static void menu(Home h,Home.Msg m,ActionBarUI.Menu menu,Runnable refresh){
  if(m.trash)return;
  boolean demo=h.demo,starred=saved(h,m);
  menu.put(starred?"取消收藏":"收藏短信",()->{
   if(demo!=h.demo||h.pref.contains(Features.binKey(m.id)))return;
   if(starred)h.edit().remove(star(m.id)).apply();else h.edit().putBoolean(star(m.id),true).apply();
   h.toast(starred?"已取消收藏":"已收藏 · 设置中可查看");refresh.run();
  });
  if(!Scope.canDelete(m.type))return;
  if(m.systemLocked){menu.put("系统已锁定",()->h.toast("原短信已锁定，Dotlet 会保留锁定"));return;}
  menu.put(m.locked?"解除锁定":"锁定防删除",()->{
   if(demo!=h.demo||h.pref.contains(Features.binKey(m.id)))return;
   if(m.locked)h.edit().remove(lock(m.id)).apply();else h.edit().putBoolean(lock(m.id),true).apply();
   m.locked=!m.locked;
   h.toast(m.locked?"已锁定 · Dotlet 内防误删":"已解除锁定");refresh.run();
  });
 }
 static void toolbar(Home h,LinearLayout panel,AlertDialog dialog){
  h.gap(panel,10);LinearLayout tools=h.row();panel.addView(tools,F,W);
  h.flex(tools,h.button("收藏夹",h.ACCENT,h.FIELD,()->{dialog.dismiss();new Library(h,"",true).open(false);}));
  h.gap(tools,6);
  h.flex(tools,h.button("定时发送",h.ACCENT,h.FIELD,()->{dialog.dismiss();Planner.manage(h);}));
  h.gap(tools,6);
  h.flex(tools,h.button("验证码清理",h.ACCENT,h.FIELD,()->{dialog.dismiss();Cleanup.open(h);}));
  for(int i=0;i<tools.getChildCount();i+=2){
   TextView t=(TextView)tools.getChildAt(i);h.pad(t,1,8);t.setSingleLine();
   t.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  }
 }
}
