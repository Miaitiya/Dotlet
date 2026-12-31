package cn.oneuiplus.sms;

import android.app.AlertDialog;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import static cn.oneuiplus.sms.Home.*;

final class HistoryDialog {
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Home h;
    private final Runnable refresh;
    private final AiMode target;
    private final boolean switching;
    private final HistoryScan scan;
    private final AlertDialog dialog;
    private final LinearLayout body;
    private TextView status;
    private ProgressBar bar;
    private boolean processing;

    HistoryDialog(Home home,AiMode mode,Runnable refresh){
        h=home;this.refresh=refresh;target=mode;
        switching=mode!=AiEngine.mode(h);
        scan=new HistoryScan(h,mode);
        body=h.col();h.pad(body,21,20);
        ScrollView scroll=new ScrollView(h);scroll.addView(body);
        dialog=new AlertDialog.Builder(h).setView(scroll).create();
        dialog.setOnDismissListener(d->{
            scan.cancel.cancel();
            if(h.history==this)h.history=null;
        });
    }
    void close(){scan.cancel.cancel();dialog.dismiss();}
    private boolean live(){
        return h.history==this&&h.started&&!h.isFinishing()&&!h.isDestroyed()
            &&dialog.isShowing()&&!scan.cancel.isCanceled();
    }
    private void title(String text){
        body.removeAllViews();
        LinearLayout header=h.row();
        header.addView(h.glow.new Brick(-1),h.d(25),h.d(25));h.gap(header,10);
        h.flex(header,h.txt(text,20,h.INK,true));body.addView(header,F,W);h.gap(body,12);
        if(scan.demo)note("演示模式 · 只处理示例短信");
    }
    private void note(String text){
        TextView label=h.txt(text,14,h.SUB,false);label.setLineSpacing(h.d(2),1.08f);
        body.addView(label,F,W);h.gap(body,9);
    }
    private void action(String text,boolean primary,Runnable click){
        TextView b=h.button(text,primary?Color.WHITE:h.ACCENT,primary?h.FILL:h.TINT,click);
        b.setMinHeight(h.d(46));h.gap(body,7);body.addView(b,F,W);
    }
    private void cancelButton(){
        h.gap(body,6);body.addView(h.button("取消",h.SUB,0,this::close),F,W);
    }
    private void onlyNew(){
        if(!switching)return;
        action("仅应用于新短信",false,()->{
            if(!live())return;
            h.edit().putString("aiMode",target.name()).apply();
            close();refresh.run();h.toast("已切换到"+target.title+"模式，历史分类未变");
        });
    }
    private void waiting(String message){
        status=h.txt(message,15,h.SUB,false);body.addView(status,F,W);
        h.gap(body,10);bar=new ProgressBar(h,null,android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);body.addView(bar,F,h.d(10));h.gap(body,12);
    }
    void open(boolean undo){
        if(!h.loaded||h.demo==Delivery.active(h)){h.toast("短信正在加载，请稍后再试");return;}
        if(h.history!=null)return;
        h.history=this;dialog.show();
        if(undo){
            try{commit(HistoryPlan.decode(h.pref.getStringSet(scan.undoKey,Collections.emptySet()),scan.demo),true);}
            catch(RuntimeException ex){fail();}
            return;
        }
        title(target.title+"模式 · 效果预览");
        note(target.summary);
        waiting("正在本机扫描历史来信…");
        onlyNew();cancelButton();
        worker.execute(()->{
            try{
                HistoryPlan plan=scan.preview((done,total)->h.runOnUiThread(()->{
                    if(!live()||processing)return;
                    status.setText("本机扫描中   "+done+" / "+total+" 条");
                    bar.setIndeterminate(false);bar.setMax(total);bar.setProgress(done);
                }));
                h.runOnUiThread(()->{if(live())preview(plan);});
            }catch(RuntimeException|LinkageError error){h.runOnUiThread(this::fail);}
        });
    }
    private void metric(LinearLayout panel,String label,int count,int color){
        LinearLayout row=h.row();h.flex(row,h.txt(label,15,h.INK,false));
        row.addView(h.txt(count+" 条",17,color,true));panel.addView(row,F,h.d(36));
    }
    private void preview(HistoryPlan p){
        title(target.title+"模式 · 效果预览");note(target.summary);
        LinearLayout stats=h.col();h.pad(stats,15,8);stats.setBackground(h.shape(h.FIELD,17));
        metric(stats,"新增拦截 · 商业营销",p.marketing,h.ACCENT);
        metric(stats,"新增拦截 · 疑似诈骗",p.fraud,p.fraud==0?h.ACCENT:h.RED);
        metric(stats,"移出拦截箱",p.restored,h.ACCENT);
        body.addView(stats,F,W);h.gap(body,12);
        note("共检查 "+p.scanned+" 条来信，跳过 "+p.skipped+" 条。手动处理、白名单、锁定、回收站及规则已判定的短信保持不变。");
        if(p.changes.isEmpty()){
            note("历史分类没有变化。");
            if(switching){onlyNew();cancelButton();}
            else action("完成",true,this::close);
            return;
        }
        note("仅更改分类，不删除短信。恢复后按原归档状态显示。"+(h.pref.contains(scan.undoKey)?"本次将替换上次的撤销记录。":"整理后可撤销。"));
        action(switching?"同时整理历史短信":"整理历史短信 · "+p.changes.size()+" 条",true,()->commit(p,false));
        onlyNew();cancelButton();
    }
    private void commit(HistoryPlan plan,boolean undo){
        if(!live()||processing)return;
        processing=true;
        title(undo?"撤销上次整理":"整理历史短信");
        waiting("正在核对短信状态…");cancelButton();
        worker.execute(()->{
            try{
                HistoryPlan checked=scan.check(plan);
                h.runOnUiThread(()->{
                    if(!live())return;
                    HistoryPlan result;
                    try{result=scan.apply(checked,undo);}
                    catch(RuntimeException e){fail();return;}
                    int changed=result.changes.size();
                    int skipped=plan.changes.size()-changed;
                    close();refresh.run();
                    if(changed>0)h.refreshFilter();
                    String msg=(undo?"已撤销 ":"已整理 ")+changed+" 条"+(skipped>0?"，跳过已变化的 "+skipped+" 条":"");
                    if(undo||changed==0){h.toast(msg);return;}
                    new AlertDialog.Builder(h).setTitle(msg)
                        .setMessage("新增拦截 "+(result.marketing+result.fraud)+" 条，移出拦截箱 "+result.restored+" 条。\n\n也可稍后在设置中撤销。撤销仅还原历史分类，保留当前档位。")
                        .setPositiveButton("完成",null)
                        .setNegativeButton("撤销整理",(d,i)->new HistoryDialog(h,AiEngine.mode(h),refresh).open(true)).show();
                });
            }catch(RuntimeException|LinkageError error){h.runOnUiThread(this::fail);}
        });
    }
    private void fail(){
        if(!live())return;
        title("未更改历史分类");
        note(AiEngine.unavailable()?"本地模型暂不可用，请重新开启 AI 后重试。":"未能核对短信或设置已变化，请重新扫描。");
        if(!processing)onlyNew();
        action("关闭",false,this::close);
        refresh.run();
    }
}
