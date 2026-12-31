package cn.oneuiplus.sms;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import static cn.oneuiplus.sms.Home.*;
import static cn.oneuiplus.sms.MmsStore.*;

final class MmsHub {
 final Home h;
 final MmsCompose compose;
 AlertDialog dialog;
 LinearLayout rows;
 ScrollView scroll;
 TextView prev,next,nav;
 int page,generation;
 MmsHub(Home h){this.h=h;compose=new MmsCompose(h);}
 void bubble(LinearLayout block,Home.Msg message,TextView body,boolean incoming){
  Row r=message.mms;
  LinearLayout group=h.col();group.setBackground(h.glow.bubble(incoming));
  group.setOnLongClickListener(v->{h.actions.message(message);return true;});
  group.setOnClickListener(v->detail(r));
  if(!message.junk)for(Attachment f:r.files)if(f.mime.startsWith("image/")){
   int width=Math.max(h.d(150),Math.min(h.d(254),Math.round(h.width*(h.wide?.40f:.68f))));
   ImageView preview=new ImageView(h);
   preview.setBackground(h.shape(h.FIELD,13));preview.setClipToOutline(true);
   preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
   preview.setContentDescription("查看彩信图片");preview.setOnClickListener(v->view(f));
   preview.setOnLongClickListener(v->{h.actions.message(message);return true;});
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(width,Math.round(width*.67f));
   lp.setMargins(h.d(6),h.d(6),h.d(6),0);group.addView(preview,lp);
   preview.post(()->{
    if(!preview.isAttachedToWindow())return;
    io.execute(()->{
     Bitmap thumb=null;
     try{thumb=MmsCompose.decode(h,f.uri,550);}catch(Exception ignored){}
     Bitmap b=thumb;
     h.runOnUiThread(()->{
      if(!preview.isAttachedToWindow()||h.isDestroyed())return;
      if(b==null)preview.setVisibility(View.GONE);else preview.setImageBitmap(b);
     });
    });
   });
   break;
  }
  body.setBackground(null);body.setOnClickListener(v->detail(r));
  group.addView(body,W,W);block.addView(group,W,W);
 }
 void options(LinearLayout panel,AlertDialog parent){
  panel.addView(h.txt("彩信",15,h.ACCENT,true));h.gap(panel,6);
  panel.addView(h.button("查看与发送彩信",h.ACCENT,h.TINT,()->{parent.dismiss();open();}),F,W);
  Switch auto=new Switch(h),roam=new Switch(h);
  auto.setText("自动下载新彩信");roam.setText("允许漫游时自动下载");
  auto.setChecked(h.pref.getBoolean(MmsTransfer.AUTO,false));roam.setChecked(h.pref.getBoolean(MmsTransfer.ROAM,false));
  roam.setEnabled(auto.isChecked());
  for(Switch s:new Switch[]{auto,roam}){s.setTextColor(h.INK);s.setTextSize(15);panel.addView(s,F,h.d(46));}
  auto.setOnCheckedChangeListener((v,on)->{h.edit().putBoolean(MmsTransfer.AUTO,on).apply();roam.setEnabled(on);});
  roam.setOnCheckedChangeListener((v,on)->h.edit().putBoolean(MmsTransfer.ROAM,on).apply());
  panel.addView(h.txt("默认手动下载。自动下载需识别原卡，漫游默认暂停。运营商可能收费。附件上限按整条彩信 8 MB 计算。",13,h.SUB,false));
 }
 void open(){
  if(!Delivery.active(h)){h.toast("请先设为默认短信应用");return;}
  if(dialog!=null&&dialog.isShowing()){reload();return;}
  LinearLayout pageView=h.col();h.pad(pageView,16,14);
  LinearLayout top=h.row();pageView.addView(top,F,W);
  h.flex(top,h.txt("彩信",22,h.INK,true));
  top.addView(h.button("新建彩信",Color.WHITE,h.FILL,()->compose.begin("")));
  h.gap(top,4);top.addView(h.button("关闭",h.ACCENT,0,()->dialog.dismiss()));
  h.gap(pageView,10);scroll=new ScrollView(h);rows=h.col();scroll.addView(rows);h.flex(pageView,scroll);
  LinearLayout bar=h.row();pageView.addView(bar,F,W);
  prev=h.button("上一页",h.ACCENT,h.TINT,()->{if(page>0){page--;reload();}});
  next=h.button("下一页",h.ACCENT,h.TINT,()->{page++;reload();});
  nav=h.txt("",13,h.SUB,false);nav.setGravity(Gravity.CENTER);
  bar.addView(prev);h.flex(bar,nav);bar.addView(next);
  dialog=new AlertDialog.Builder(h).setView(pageView).create();dialog.show();
  dialog.getWindow().setLayout(Math.min(h.width>0?h.width:h.d(560),h.d(560)),F);
  page=0;reload();
 }
 void reload(){
  if(dialog==null||!dialog.isShowing())return;
  if(!Delivery.active(h)){dialog.dismiss();return;}
  int job=++generation,offset=page;
  prev.setEnabled(false);next.setEnabled(false);nav.setText("读取中…");
  io.execute(()->{
   List<Row> result=null;
   try{result=list(h,offset);}catch(RuntimeException ignored){}
   final List<Row> batch=result;
   h.runOnUiThread(()->{
    if(h.isDestroyed()||!dialog.isShowing()||job!=generation||!Delivery.active(h))return;
    rows.removeAllViews();
    boolean more=batch!=null&&batch.size()>20;
    prev.setEnabled(page>0);next.setEnabled(more);prev.setAlpha(page>0?1:.35f);next.setAlpha(more?1:.35f);
    nav.setText("第 "+(page+1)+" 页  ·  刷新");nav.setOnClickListener(v->reload());
    if(batch==null||batch.isEmpty()){
     TextView msg=h.txt(batch==null?"无法读取彩信，请检查权限或点下方刷新":"暂无彩信\n收到彩信后可在这里下载和查看附件",15,h.SUB,false);
     msg.setGravity(Gravity.CENTER);h.pad(msg,10,60);rows.addView(msg,F,W);
    }else for(int i=0;i<Math.min(batch.size(),20);i++)card(batch.get(i));
    scroll.scrollTo(0,0);
   });
  });
 }
 String label(Row r){
  if(r.party.isEmpty())return "未知号码";
  String who=h.people.name(Rules.address(r.party));
  return who==null||who.isEmpty()?r.party:who;
 }
 String meta(Row r){
  String s=MmsTransfer.status(h,r);
  if(s.isEmpty())s=r.pending()?"待下载":r.box==5?"发送失败":r.box==4?"发送未确认":r.incoming()?"收到":"已发送";
  if(r.pending()&&r.expired())s="已过期";
  String tag=h.cards.tag(r.sim);
  return new SimpleDateFormat("yyyy/M/d HH:mm",Locale.CHINA).format(new Date(r.time*1000))+
   (tag.isEmpty()?"":"  ·  "+tag)+"  ·  "+s;
 }
 void card(Row r){
  LinearLayout card=h.col();h.pad(card,14,14);card.setBackground(h.shape(h.FIELD,18));
  card.addView(h.one((r.incoming()&&!r.read?"●  ":"")+label(r),17,r.incoming()&&!r.read?h.ACCENT:h.INK,true),F,W);h.gap(card,6);
  String content=r.summary().trim();
  if(!content.isEmpty()){
   TextView snippet=h.txt(content,15,h.INK,false);snippet.setMaxLines(2);snippet.setEllipsize(android.text.TextUtils.TruncateAt.END);
   card.addView(snippet,F,W);h.gap(card,7);
  }
  if(r.pending()||!r.files.isEmpty()){
   String info=r.pending()?(r.size>0?((r.size+1023)/1024)+" KB  ·  ":"")+"点按查看下载选项":r.files.size()+" 个附件  ·  "+r.files.get(0).label();
   card.addView(h.txt(info,14,h.ACCENT,true),F,W);h.gap(card,7);
  }
  card.addView(h.txt(meta(r),13,h.SUB,false),F,W);
  card.setOnClickListener(v->detail(r));rows.addView(card,F,W);h.gap(rows,9);
 }
 void detail(Row r){
  LinearLayout body=h.col();h.pad(body,20,18);ScrollView wrap=new ScrollView(h);wrap.addView(body);
  AlertDialog d=new AlertDialog.Builder(h).setView(wrap).setNegativeButton("返回",null).create();
  body.addView(h.txt(label(r),20,h.INK,true));h.gap(body,6);
  if(!label(r).equals(r.party))body.addView(h.txt(r.party,14,h.SUB,false));
  body.addView(h.txt(meta(r),13,h.SUB,false));h.gap(body,14);
  if(!r.title.isEmpty()){body.addView(h.txt(r.title,16,h.INK,true));h.gap(body,10);}
  if(!r.text.isEmpty()){
   TextView txt=h.txt(r.text,16,h.INK,false);txt.setTextIsSelectable(true);txt.setLineSpacing(h.d(3),1.08f);
   body.addView(txt,F,W);h.gap(body,10);
  }
  if(r.incoming()&&!r.summary().trim().isEmpty()&&AiEngine.enabled(h)){
   TextView badge=h.txt("",14,h.ACCENT,true);body.addView(badge,F,W);
   String s=r.summary();AiEngine.request(h,s.substring(0,Math.min(2000,s.length())),hint->{
    if(d.isShowing()&&hint!=AiText.Hint.NONE)badge.setText("AI 提示  ·  "+hint.label+"（仅分析文字）");
   });
  }
  if(r.pending()){
   boolean valid=Cards.active(h).containsKey(r.sim);
   String reason=r.expired()?"这条彩信已超过下载期限":!valid?"无法识别原卡，请检查 SIM 卡及读取权限":
    r.size>LIMIT?"超过 8 MB 下载上限":MmsTransfer.busy(h,r)?"正在下载，请稍后刷新":"";
   body.addView(h.txt(reason.isEmpty()?"使用原卡下载"+(r.size>0?"约 "+((r.size+1023)/1024)+" KB":"")+"。可能产生运营商及漫游费用。":reason,14,h.SUB,false));
   if(reason.isEmpty()){
    h.gap(body,12);
    body.addView(h.button("确认下载",Color.WHITE,h.FILL,()->{
     d.dismiss();
     io.execute(()->{try{MmsTransfer.download(h,r);}catch(Exception e){h.runOnUiThread(()->h.toast("未能开始下载，请检查原卡和移动网络"));}});
    }),F,W);
   }
   if(!r.read){
    h.gap(body,8);body.addView(h.button("仅标为已读",h.ACCENT,h.FIELD,()->{
     d.dismiss();io.execute(()->{try{readByUser(h,r);Delivery.changed(h);}catch(RuntimeException ignored){}});
    }),F,W);
   }
  }else{
   for(Attachment f:r.files){
    h.gap(body,10);LinearLayout row=h.row();body.addView(row,F,W);
    h.flex(row,h.button("查看"+f.label(),h.ACCENT,h.TINT,()->view(f)));
    h.gap(row,8);row.addView(h.button("另存为",h.ACCENT,h.FIELD,()->compose.save(f)));
   }
   if(!r.read&&r.incoming())io.execute(()->{try{readByUser(h,r);Delivery.changed(h);}catch(RuntimeException ignored){}});
  }
  String n=Rules.address(r.party);
  if(n.matches("[+]?[0-9]{3,15}")){
   h.gap(body,14);body.addView(h.button("向此号码发送图片",h.ACCENT,h.FIELD,()->{d.dismiss();compose.begin(n);}),F,W);
  }
  d.show();
 }
 void view(Attachment f){
  if(f.mime.startsWith("image/")){
   ImageView view=new ImageView(h);view.setAdjustViewBounds(true);view.setMinimumHeight(h.d(180));view.setScaleType(ImageView.ScaleType.FIT_CENTER);
   AlertDialog d=new AlertDialog.Builder(h).setView(view).setNegativeButton("关闭",null).show();
   io.execute(()->{
    try{Bitmap b=MmsCompose.decode(h,f.uri,1920);h.runOnUiThread(()->{if(d.isShowing())view.setImageBitmap(b);});}
    catch(Exception ex){h.runOnUiThread(()->{d.dismiss();h.toast("无法预览这张图片");});}
   });
  }else if(f.mime.startsWith("audio/")||f.mime.startsWith("video/")){
   VideoView v=new VideoView(h);v.setMinimumHeight(h.d(180));
   MediaController controls=new MediaController(h);v.setMediaController(controls);
   AlertDialog d=new AlertDialog.Builder(h).setTitle("播放"+f.label()).setView(v).setNegativeButton("关闭",null).show();
   d.setOnDismissListener(x->v.stopPlayback());
   v.setOnErrorListener((m,a,b)->{d.dismiss();h.toast("系统无法播放此格式");return true;});
   v.setVideoURI(f.uri);v.start();
  }else h.toast("该格式仅支持另存为");
 }
}
