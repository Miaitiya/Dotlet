package cn.oneuiplus.sms;

import ai.onnxruntime.*;
import android.app.Service;
import android.content.Intent;
import android.os.*;
import android.util.Log;
import java.io.*;
import java.util.Collections;
import static cn.oneuiplus.sms.AiText.Hint;

/** Non-exported secondary process. Only this process loads native inference code. */
public final class ModelService extends Service {
    static final String DESCRIPTOR="cn.oneuiplus.sms.IModel";
    static final int RUN=IBinder.FIRST_CALL_TRANSACTION;
    private OrtSession session;
    private boolean closed;
    private final Binder endpoint=new Binder() {
        @Override protected boolean onTransact(int code,Parcel in,Parcel out,int flags) throws RemoteException {
            if(code!=RUN) return super.onTransact(code,in,out,flags);
            in.enforceInterface(DESCRIPTOR);
            if(Binder.getCallingUid()!=android.os.Process.myUid()) throw new SecurityException();
            long[] ids=new long[80];
            in.readLongArray(ids);
            int result=score(ids);
            out.writeNoException();
            out.writeInt(result);
            return true;
        }
    };
    @Override public IBinder onBind(Intent intent) { return endpoint; }
    private void load() throws Exception {
        byte[] bytes=new byte[11468532];
        try(DataInputStream in=new DataInputStream(getAssets().open("ai/tiny3-w8.onnx"))) {
            in.readFully(bytes);
            if(in.read()!=-1) throw new IOException("Model size");
        }
        OrtEnvironment env=OrtEnvironment.getEnvironment();
        try(OrtSession.SessionOptions opts=new OrtSession.SessionOptions()) {
            // The 0.8 ARM64 path executed SME2 on an SME-only device.
            opts.addConfigEntry("mlas.disable_kleidiai","1");
            opts.setIntraOpNumThreads(2);
            opts.setInterOpNumThreads(1);
            session=env.createSession(bytes,opts);
        }
    }
    private Hint run(long[] ids) throws Exception {
        try(OnnxTensor input=OnnxTensor.createTensor(OrtEnvironment.getEnvironment(),new long[][]{ids});
            OrtSession.Result outputs=session.run(Collections.singletonMap("ids",input))) {
            return AiText.classify(((float[][])outputs.get(0).getValue())[0]);
        }
    }
    private synchronized int score(long[] ids) {
        if(closed) return -1;
        try {
            if(session==null) load();
            return run(ids).ordinal();
        } catch(Exception|LinkageError ex) {
            Log.w("DotletAI","Engine unavailable: "+ex.getClass().getSimpleName());
            return -1;
        }
    }
    @Override public synchronized void onDestroy() {
        closed=true;
        if(session!=null) try {session.close();} catch(Exception|LinkageError ignored) {}
        session=null;
        super.onDestroy();
    }
}
