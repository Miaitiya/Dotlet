package cn.oneuiplus.sms;
import android.app.*;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;

final class KeywordPanel {
 private final Home h;
 private final LinearLayout content,list;
 private final EditText input;
 private final TextView count;
 private final AlertDialog window;
 private final Switch smart;
 private final ScrollView scroll;
 private Keywords model;
 private static final int F=-1,W=-2;

 KeywordPanel(Home host){
  h=host;
  scroll=new ScrollView(h);
  content=h.col();h.pad(content,20,12);scroll.addView(content);
  content.addView(h.txt("命中任一词就移入拦截箱，可随时恢复。验证码、取件码和交易通知优先保留。",14,h.SUB,false),F,W);
  h.gap(content,14);
  LinearLayout entry=h.row();
  input=h.input("例如  免息借款");
  input.setSingleLine(true);input.setImeOptions(EditorInfo.IME_ACTION_DONE);
  input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4096)});
  input.setOnEditorActionListener((v,id,e)->{if(id!=EditorInfo.IME_ACTION_DONE)return false;add();return true;});
  h.flex(entry,input);h.gap(entry,8);entry.addView(h.button("添加",Color.WHITE,h.FILL,this::add));
  content.addView(entry,F,W);
  h.gap(content,6);
  content.addView(h.txt("多个词用逗号分开。自动忽略空格、标点和大小写。",12,h.SUB,false),F,W);
  h.gap(content,12);
  LinearLayout actions=h.row();content.addView(actions,F,W);
  h.flex(actions,h.button("常用词库",h.ACCENT,h.TINT,this::choose));
  h.gap(actions,10);h.flex(actions,h.button("测试短信",h.ACCENT,h.TINT,this::test));
  h.gap(content,18);
  count=h.txt("",15,h.INK,true);content.addView(count,F,W);
  list=h.col();content.addView(list,F,W);
  h.gap(content,14);
  smart=new Switch(h);smart.setText("规则过滤营销和刷单");smart.setTextSize(15);smart.setTextColor(h.INK);
  smart.setChecked(h.pref.getBoolean("smart",true));content.addView(smart,F,h.d(44));
  smart.setOnCheckedChangeListener((b,on)->{
   h.edit().putBoolean("smart",on).apply();h.refreshFilter();
  });
  content.addView(h.txt("独立于 AI 和关键词。规则结合营销内容和退订指令判断，不会只凭「退订」拦截。",12,h.SUB,false),F,W);
  h.gap(content,10);
  content.addView(h.button("高级规则  ·  号码、正则与导入导出",h.ACCENT,h.FIELD,()->{
   windowClose();h.advanced();
  }),F,W);
  h.gap(content,8);
  content.addView(h.txt("更改即时生效。手动移入或恢复过的短信保持原位置。",12,h.SUB,false));
  window=new AlertDialog.Builder(h).setTitle("关键词拦截").setView(scroll).setPositiveButton("完成",null).create();
  content.setFocusableInTouchMode(true);content.requestFocus();refresh();
 }
 void windowClose(){window.dismiss();}
 void show(String pending){
  input.setText(pending);input.setSelection(input.length());
  window.show();
  window.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
 }
 void save(Bundle b){if(window.isShowing())b.putString("keywordDraft",input.getText().toString());}
 private void refresh(){
  model=new Keywords(h.pref.getString("rules",""));
  list.removeAllViews();
  int active=0;
  for(Keywords.Item item:model.items){
   if(item.enabled)active++;
   LinearLayout row=h.row();row.setMinimumHeight(h.d(50));
   TextView label=h.txt(item.value,16,item.enabled?h.INK:h.SUB,false);
   label.setMaxLines(3);label.setEllipsize(android.text.TextUtils.TruncateAt.END);
   label.setOnClickListener(v->editWord(item));h.flex(row,label);
   row.addView(h.button("编辑",h.ACCENT,0,()->editWord(item)));
   Switch sw=new Switch(h);sw.setContentDescription("拦截 "+item.value);sw.setChecked(item.enabled);
   sw.setOnCheckedChangeListener((button,on)->{
    try{commit(model.change(item,item.value,on));}
    catch(IllegalArgumentException ex){button.setChecked(!on);h.toast(ex.getMessage());}
   });
   row.addView(sw,W,h.d(48));list.addView(row,F,W);
   View line=new View(h);line.setBackgroundColor(h.DIVIDER);list.addView(line,F,1);
  }
  count.setText("我的关键词   "+active+" / "+model.items.size()+" 已启用");
  if(model.items.isEmpty()){
   TextView empty=h.txt("还没有自定义词，试试从常用词库添加。",13,h.SUB,false);h.pad(empty,0,12);list.addView(empty);
  }
 }
 private void commit(String rules){
  h.edit().putString("rules",rules).apply();refresh();h.refreshFilter();
 }
 private void add(){
  try{
   int old=model.items.size();
   commit(model.addMany(input.getText().toString()));
   input.setText("");input.clearFocus();content.requestFocus();
   h.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
   h.toast("已添加 "+(model.items.size()-old)+" 个关键词");
  }catch(IllegalArgumentException ex){input.setError(ex.getMessage());input.requestFocus();}
 }
 private void editWord(Keywords.Item item){
  LinearLayout page=h.col();h.pad(page,20,10);EditText e=h.input("输入关键词");e.setSingleLine(true);e.setText(item.value);page.addView(e,F,W);
  AlertDialog dlg=new AlertDialog.Builder(h).setTitle("编辑关键词").setView(page)
   .setNegativeButton("取消",null).setNeutralButton("删除",null).setPositiveButton("保存",null).show();
  dlg.getButton(-1).setOnClickListener(v->{
   try{commit(model.change(item,e.getText().toString(),item.enabled));dlg.dismiss();}
   catch(IllegalArgumentException ex){e.setError(ex.getMessage());}
  });
  dlg.getButton(-3).setTextColor(h.RED);
  dlg.getButton(-3).setOnClickListener(v->new AlertDialog.Builder(h).setTitle("删除这个关键词？").setMessage(item.value)
   .setNegativeButton("取消",null).setPositiveButton("删除",(x,y)->{commit(model.change(item,null,false));dlg.dismiss();}).show());
 }
 private void choose(){
  LinearLayout page=h.col();h.pad(page,18,12);ScrollView wrap=new ScrollView(h);wrap.addView(page);
  page.addView(h.txt("勾选需要的词，默认不添加。每个词独立命中，退订话术可能误拦服务通知，请谨慎选择。",14,h.SUB,false),F,W);
  ArrayList<CheckBox> boxes=new ArrayList<>();Set<String> used=new HashSet<>();
  for(Keywords.Item i:model.items)used.add(Rules.clean(i.value));
  for(String[] pack:Keywords.PRESETS){
   h.gap(page,12);page.addView(h.txt(pack[0],15,h.ACCENT,true));
   LinearLayout row=null;
   for(int i=1;i<pack.length;i++){
    if(i%2==1){row=h.row();page.addView(row,F,W);}
    CheckBox box=new CheckBox(h);box.setText(pack[i]);box.setTextSize(14);box.setMinHeight(h.d(46));h.flex(row,box);
    if(used.contains(Rules.clean(pack[i]))){box.setChecked(true);box.setEnabled(false);box.setTextColor(h.SUB);}
    else{boxes.add(box);box.setTextColor(h.INK);}
   }
  }
  AlertDialog dlg=new AlertDialog.Builder(h).setTitle("常用词库").setView(wrap).setNegativeButton("取消",null).setPositiveButton("添加所选",null).show();
  dlg.getButton(-1).setEnabled(false);
  for(CheckBox b:boxes)b.setOnCheckedChangeListener((v,on)->{
   int sum=0;for(CheckBox e:boxes)if(e.isChecked())sum++;
   dlg.getButton(-1).setEnabled(sum>0);dlg.getButton(-1).setText("添加所选 ("+sum+")");
  });
  dlg.getButton(-1).setOnClickListener(v->{
   StringBuilder selected=new StringBuilder();for(CheckBox b:boxes)if(b.isChecked())selected.append(b.getText()).append('\n');
   try{commit(model.addMany(selected.toString()));dlg.dismiss();h.toast("已添加所选关键词");}
   catch(IllegalArgumentException ex){h.toast(ex.getMessage());}
  });
 }
 private void test(){
  LinearLayout page=h.col();h.pad(page,20,12);ScrollView wrap=new ScrollView(h);wrap.addView(page);
  page.addView(h.txt("仅测试已保存的规则，不含 AI。测试内容不发送、不保存。",13,h.SUB,false),F,W);
  h.gap(page,12);EditText address=h.input("发件号码（选填）");address.setSingleLine(true);page.addView(address,F,W);
  h.gap(page,10);EditText body=h.input("输入或粘贴短信内容");body.setMinLines(3);body.setMaxLines(6);body.setGravity(Gravity.TOP);page.addView(body,F,W);
  h.gap(page,14);TextView result=h.txt("",16,h.INK,true);page.addView(result,F,W);
  AlertDialog dlg=new AlertDialog.Builder(h).setTitle("测试短信").setView(wrap).setNegativeButton("关闭",null).setPositiveButton("测试",null).show();
  dlg.getButton(-1).setOnClickListener(v->{
   if(body.getText().toString().trim().isEmpty()){body.setError("请输入短信内容");return;}
   Rules.Hit hit=Delivery.rules(h).check(address.getText().toString(),body.getText().toString());
   result.setText((hit.filtered()?"移入拦截箱":"保留在收信箱")+"  ·  "+hit.reason);
   result.setTextColor(hit.filtered()?h.RED:h.ACCENT);
   h.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(body.getWindowToken(),0);
   wrap.post(()->wrap.fullScroll(View.FOCUS_DOWN));
  });
 }
}
