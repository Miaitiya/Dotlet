package cn.oneuiplus.sms;


import android.content.Context;
import android.content.res.AssetManager;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static cn.oneuiplus.sms.AiText.Hint;

/** Only token IDs cross the private service boundary. No persistent labels. */
final class AiEngine {
    private static final ExecutorService uiJobs=Executors.newSingleThreadExecutor();
    private static final ExecutorService alertJobs=Executors.newSingleThreadExecutor();
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static final LruCache<String,Hint> cache=new LruCache<>(256);
    private static final AtomicInteger epoch=new AtomicInteger();
    private static volatile boolean failed;
    // Only touch these under the engine monitor, never from the main thread.
    private static AiText tokenizer;
    private static ModelClient client;
    static boolean enabled(Context c) { return Bundled.risk && Delivery.prefs(c).getBoolean("aiHints",true); }
    static AiMode mode(Context c) {
        return AiMode.from(Delivery.prefs(c).getString("aiMode",null));
    }
    static boolean unavailable() { return failed; }
    static void setEnabled(Context c,boolean on) {
        Delivery.prefs(c).edit().putBoolean("aiHints",on).apply();
        epoch.incrementAndGet();
        cache.evictAll();
        if(!on) uiJobs.execute(()->release());
    }
    private static synchronized void release() {
        if(client!=null) client.close();
        client=null;
        tokenizer=null;
        failed=false;
        cache.evictAll();
    }
    private static void init(AssetManager assets) throws Exception {
        if(tokenizer==null) {
            try(Reader r=new InputStreamReader(assets.open("ai/vocab.txt"),StandardCharsets.UTF_8)) {
                tokenizer=new AiText(r);
            }
        }
    }
    private static void connect(Context c) throws Exception {
        client=new ModelClient(c);
        if(client.predict(tokenizer.encode("今天回来一起吃饭"))!=Hint.NONE ||
           client.predict(tokenizer.encode("【山谷茶铺】第二杯半价，周末到店买一送一，会员专享优惠"))!=Hint.AD ||
           client.predict(tokenizer.encode("您已开通百万保障，如不取消每月将扣费，请下载会议软件开启屏幕共享办理退保"))!=Hint.FRAUD)
            throw new IOException("Self test failed");
        android.util.Log.i("DotletAI","0.10.0 CPU self-test OK (3/3)");
    }
    private static synchronized Hint infer(Context c,String body,int token) {
        if(token!=epoch.get() || !enabled(c) || failed) return Hint.NONE;
        try {
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8));
            String key=android.util.Base64.encodeToString(hash,android.util.Base64.NO_WRAP);
            Hint hit=cache.get(key);
            if(hit!=null) return hit;
            init(c.getAssets());
            long[] ids=tokenizer.encode(body);
            Hint result=Hint.NONE;
            if(ids!=null) {
                if(client==null) connect(c);
                result=client.predict(ids);
            }
            if(epoch.get()!=token) return Hint.NONE;
            cache.put(key,result);
            return result;
        } catch(Exception|LinkageError e) {
            release();
            failed=true;
            android.util.Log.w("DotletAI","Using rules only: "+e.getClass().getSimpleName());
            return Hint.NONE;
        }
    }
    // The SMS is already persisted. On timeout always deliver without an AI block.
    static Hint incoming(Context c,String body,boolean canBlock) {
        if(!enabled(c)||failed) return Hint.NONE;
        int token=epoch.get();
        Future<Hint> task=alertJobs.submit(()->infer(c,body,token));
        try {
            Hint hit=task.get(canBlock?1600:450,TimeUnit.MILLISECONDS);
            return token==epoch.get()?hit:Hint.NONE;
        } catch(InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch(ExecutionException|TimeoutException ignored) {}
        task.cancel(false);
        return Hint.NONE;
    }
    // Background scanner only. Fail the entire preview if the engine fell back to rules.
    static Hint history(Context c,String body){
        int token=epoch.get();
        Hint result=infer(c,body,token);
        if(failed||token!=epoch.get()||!enabled(c))throw new IllegalStateException("AI unavailable");
        return result;
    }
    interface Callback { void show(Hint result); }
    static void request(Context c,String body,Callback callback) {
        Context app=c.getApplicationContext();
        int token=epoch.get();
        uiJobs.execute(()->{
            Hint result=HintPolicy.review(infer(app,body,token),body);
            main.post(()->{if(epoch.get()==token&&enabled(app)) callback.show(result);});
        });
    }
}
