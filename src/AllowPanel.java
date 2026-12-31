package cn.oneuiplus.sms;

import android.app.AlertDialog;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import static cn.oneuiplus.sms.Home.*;

final class AllowPanel {
 private final Home h;
 private LinearLayout rows;
 private EditText input;
 private TextView counter;
 AllowPanel(Home home){h=home;}
 private String script(){return h.pref.getString("rules","");}
 private Rules rules(){return Delivery.rules(h);}
 static boolean valid(String n){return n.matches("[+]?[0-9]{3,18}");}
 String action(String n){return rules().allow.contains(n)?"移出白名单":"加入白名单";}
 void manage(){
  LinearLayout panel=h.col();h.pad(panel,20,10);
  panel.addView(h.txt("按完整号码放行，优先于黑名单、关键词和自动拦截。手动移动的短信保留原位置，AI 仍可提醒风险。",14,h.SUB,false),F,W);
  h.gap(panel,14);
  LinearLayout entry=h.row();panel.addView(entry,F,W);
  input=h.input("输入完整号码");
  input.setSingleLine();input.setInputType(InputType.TYPE_CLASS_PHONE);
  input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
  h.flex(entry,input);h.gap(entry,8);
  entry.addView(h.button("添加",0xffffffff,h.FILL,this::add));
  input.setOnEditorActionListener((v,action,event)->{
   if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_DONE)return false;
   add();return true;
  });
  h.gap(panel,16);counter=h.txt("",14,h.ACCENT,true);panel.addView(counter);
  rows=h.col();panel.addView(rows,F,W);
  refresh();
  ScrollView scroll=new ScrollView(h);scroll.addView(panel);
  AlertDialog dialog=new AlertDialog.Builder(h).setTitle("号码白名单").setView(scroll).setPositiveButton("完成",null).show();
  dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
 }
 private void refresh(){
  rows.removeAllViews();
  Set<String> all=new TreeSet<>(rules().allow);
  counter.setText("已放行号码  ·  "+all.size());
  if(all.isEmpty()){
   h.gap(rows,10);rows.addView(h.txt("还没有添加号码。也可以长按短信，选择「加入白名单」。",14,h.SUB,false));
  }
  for(String n:all){
   LinearLayout line=h.row();h.pad(line,0,7);
   LinearLayout name=h.col();h.flex(line,name);
   String label=h.people.name(n);
   if(!label.equals(n))name.addView(h.one(label,15,h.INK,true));
   name.addView(h.txt(n,15,h.INK,false));
   h.gap(line,6);line.addView(h.button("移除",h.RED,h.WARN,()->confirm(n,false)));
   rows.addView(line,F,W);
  }
 }
 private void add(){
  try {
   String n=AllowNumbers.number(input.getText().toString());
   if(rules().allow.contains(n)){input.setError("这个号码已在白名单中");return;}
   if(rules().deny.contains(n))confirm(n,true);else commit(n,true);
  }catch(IllegalArgumentException ex){input.setError(ex.getMessage());}
 }
 void toggle(String n){confirm(n,!rules().allow.contains(n));}
 private void confirm(String n,boolean add){
  boolean denied=rules().deny.contains(n);
  String note=add?"该号码不再受关键词和自动拦截限制。已按规则拦截的短信也将重新分类，手动移动的短信不变。":"该号码将重新按已有规则分类。";
  if(denied)note+=add?"\n此号码也在黑名单中，白名单优先。":"\n黑名单将重新生效。";
  new AlertDialog.Builder(h).setTitle(add?"加入白名单？":"移出白名单？")
   .setMessage(n+"\n\n"+note).setNegativeButton("取消",null)
   .setPositiveButton(add?"加入":"移除",(d,i)->commit(n,add)).show();
 }
 private void commit(String n,boolean add){
  try{
   String updated=AllowNumbers.update(script(),n,add);
   h.edit().putString("rules",updated).apply();
   if(rows!=null){
    if(add){
     input.setText("");input.setError(null);
     h.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
    }
    refresh();
   }
   h.ops.chosen.clear();
   h.refreshFilter();
   h.toast(add?"已加入白名单":"已移出白名单");
  }catch(IllegalArgumentException e){h.toast(e.getMessage());}
 }
}
