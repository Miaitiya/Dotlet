package cn.oneuiplus.sms;

import android.content.*;
import android.database.Cursor;
import android.os.CancellationSignal;
import android.provider.Telephony;
import java.util.*;
import static cn.oneuiplus.sms.AiMode.Block;

final class HistoryScan {
    interface Progress {void show(int done,int total);}
    static final String[] COLUMNS={"_id","date","address","body","locked"};
    final Context app;
    final SharedPreferences prefs;
    final boolean demo;
    final AiMode target;
    final CancellationSignal cancel=new CancellationSignal();
    final String script;
    final boolean smart;
    final Rules rules;
    final List<Home.Msg> samples;
    final Map<String,?> snapshot;
    final String undoKey;

    HistoryScan(Home h,AiMode target){
        app=h.getApplicationContext();prefs=h.pref;demo=h.demo;this.target=target;
        samples=demo?new ArrayList<>(h.messages):Collections.emptyList();
        snapshot=prefs.getAll();
        script=prefs.getString("rules","");smart=prefs.getBoolean("smart",true);
        rules=new Rules(script,smart);
        undoKey=undoKey(demo);
    }
    static String undoKey(boolean demo){return demo?"sampleHistoryUndo":"historyUndo";}
    boolean valid(){
        return !cancel.isCanceled()&&demo!=Delivery.active(app)
            &&smart==prefs.getBoolean("smart",true)&&script.equals(prefs.getString("rules",""));
    }
    private Cursor query(List<String> batch){
        Cursor c=app.getContentResolver().query(Telephony.Sms.CONTENT_URI,COLUMNS,
            batch==null?"type=1":Scope.where(batch.size(),false),
            batch==null?null:Scope.args(batch),"_id DESC",cancel);
        if(c==null)throw new IllegalStateException("No inbox");
        return c;
    }
    private static String key(Cursor c){return c.getString(0)+"_"+c.getLong(1);}
    private Rules.Hit candidate(String id,String n,String text,boolean locked){
        if(n==null||text==null||locked||HistoryPlan.manualOrHidden(snapshot,id))return null;
        Rules.Hit hit=rules.check(n,text);
        return HistoryPlan.eligible(snapshot,id,hit,locked)?hit:null;
    }
    private void inspect(HistoryPlan p,String id,String n,String text,boolean locked){
        cancel.throwIfCanceled();
        p.scanned++;
        Rules.Hit hit=candidate(id,n,text,locked);
        if(hit==null){p.skipped++;return;}
        Block previous=HistoryPlan.current(snapshot,id);
        Block next=Block.NONE;
        if(target!=AiMode.CONSERVATIVE){
            AiText.Hint raw=AiEngine.history(app,text);
            next=target.decide(hit,raw,HintPolicy.review(raw,text));
        }
        p.add(id,previous,next);
    }
    HistoryPlan preview(Progress progress){
        if(!valid()||!AiEngine.enabled(app))throw new IllegalStateException();
        HistoryPlan p=new HistoryPlan();
        if(demo){
            for(Home.Msg m:samples)if(m.type==1)inspect(p,m.id,m.n,m.body,m.locked);
        }else try(Cursor c=query(null)){
            int total=c.getCount();
            progress.show(0,total);
            long last=0;
            while(c.moveToNext()){
                inspect(p,key(c),c.getString(2),c.getString(3),c.getInt(4)!=0);
                long now=android.os.SystemClock.uptimeMillis();
                if(now-last>=220){last=now;progress.show(p.scanned,total);}
            }
        }
        return p;
    }

    // Resolve only the previewed IDs again. New arrivals never join a pending operation.
    HistoryPlan check(HistoryPlan plan){
        if(!valid())throw new IllegalStateException();
        HistoryPlan verified=new HistoryPlan();
        if(demo){
            for(Home.Msg m:samples){
                HistoryPlan.Change change=plan.changes.get(m.id);
                if(change!=null&&m.type==1&&!prefs.contains("removed:"+m.id)
                        &&candidate(m.id,m.n,m.body,m.locked)!=null)
                    verified.add(m.id,change.before,change.after);
            }
        }else{
            List<String> ids=new ArrayList<>(plan.changes.keySet());
            for(int i=0;i<ids.size();i+=80){
                cancel.throwIfCanceled();
                try(Cursor c=query(ids.subList(i,Math.min(i+80,ids.size())))){
                    while(c.moveToNext()){
                        String id=key(c);
                        HistoryPlan.Change change=plan.changes.get(id);
                        if(change!=null&&candidate(id,c.getString(2),c.getString(3),c.getInt(4)!=0)!=null)
                            verified.add(id,change.before,change.after);
                    }
                }
            }
        }
        return verified;
    }

    // Run on the main thread alongside manual moves and settings changes.
    HistoryPlan apply(HistoryPlan verified,boolean undo){
        cancel.throwIfCanceled();
        if(!valid()||(!undo&&!AiEngine.enabled(app)))throw new IllegalStateException();
        Map<String,?> now=prefs.getAll();
        if(!Objects.equals(snapshot.get(undoKey),now.get(undoKey)))throw new IllegalStateException();
        HistoryPlan actual=new HistoryPlan();
        List<String> hide=new ArrayList<>();
        SharedPreferences.Editor editor=prefs.edit();
        for(HistoryPlan.Change change:verified.changes.values()){
            if(!change.applies(now))continue;
            String id=change.id;
            actual.add(id,change.before,change.after);
            if(change.after==Block.NONE)editor.remove(AiMode.key(id));
            else{
                editor.putString(AiMode.key(id),change.after.name());
                hide.add(id);
            }
        }
        if(undo)editor.remove(undoKey);
        else{
            editor.putString("aiMode",target.name());
            if(!actual.changes.isEmpty())editor.putStringSet(undoKey,actual.undo());
        }
        editor.apply();
        if(!demo&&!hide.isEmpty())try{Alerts.remove(app,hide);}catch(RuntimeException ignored){}
        return actual;
    }
}
