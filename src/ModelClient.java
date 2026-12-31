package cn.oneuiplus.sms;

import android.content.*;
import android.os.*;
import java.io.IOException;
import java.util.concurrent.*;
import static cn.oneuiplus.sms.AiText.Hint;

/** Calls serialized by AiEngine on background threads. Callbacks never wait on AiEngine. */
final class ModelClient implements ServiceConnection {
    private final CountDownLatch connected=new CountDownLatch(1);
    private final Context app;
    private volatile IBinder endpoint;
    private boolean bound;
    ModelClient(Context c) throws IOException {
        app=c.getApplicationContext();
        bound=app.bindService(new Intent(app,ModelService.class),this,Context.BIND_AUTO_CREATE);
        if(!bound) throw new IOException("Inference service unavailable");
    }
    @Override public void onServiceConnected(ComponentName name,IBinder service) {
        endpoint=service;
        connected.countDown();
    }
    @Override public void onServiceDisconnected(ComponentName name) {
        endpoint=null;
        connected.countDown();
    }
    @Override public void onBindingDied(ComponentName name) { onServiceDisconnected(name); }
    @Override public void onNullBinding(ComponentName name) { onServiceDisconnected(name); }
    void close(){
        if(bound) {
            bound=false;
            try {app.unbindService(this);} catch(IllegalArgumentException ignored) {}
        }
    }
    Hint predict(long[] ids) throws Exception {
        if(!connected.await(4,TimeUnit.SECONDS)) throw new IOException("Bind timeout");
        IBinder service=endpoint;
        if(service==null) throw new DeadObjectException();
        Parcel in=Parcel.obtain(),out=Parcel.obtain();
        try {
            in.writeInterfaceToken(ModelService.DESCRIPTOR);
            in.writeLongArray(ids);
            if(!service.transact(ModelService.RUN,in,out,0)) throw new IOException("No model response");
            out.readException();
            int n=out.readInt();
            if(n<0||n>=Hint.values().length) throw new IOException("Invalid model response");
            return Hint.values()[n];
        } finally {
            in.recycle();
            out.recycle();
        }
    }
}
