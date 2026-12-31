package cn.oneuiplus.sms;

import java.io.*;
import java.text.Normalizer;
import java.util.Arrays;

/** Must match Dotlet-Train/round3/{norm,predict}.py. No Android dependencies. */
final class AiText {
    enum Hint {
        NONE(""), AD("商业营销"), FRAUD("疑似诈骗"), CHECK("待核实");
        final String label;
        Hint(String s) { label=s; }
    }
    // Round 3 strict validation threshold. Require a clear subtype as well.
    static final double STRICT=0.9972445964813232;
    private final int[] vocab=new int[65536];
    AiText(Reader source) throws IOException {
        Arrays.fill(vocab,100);
        BufferedReader r=new BufferedReader(source);
        int i=0;
        for(String s;(s=r.readLine())!=null;i++){
            if(s.length()==1) vocab[s.charAt(0)]=i;
        }
        if(i!=21128) throw new IOException("Vocabulary size");
    }
    long[] encode(String body) {
        String text=Normalizer.normalize(body,Normalizer.Form.NFKC);
        StringBuilder x=new StringBuilder();
        for(int i=0;i<text.length();i++) {
            char c=text.charAt(i);
            if(c>=0x3400 && c<=0x9fff) x.append(c);
        }
        if(x.length()<4) return null;
        if(x.length()>78) x.delete(54,x.length()-24);
        long[] ids=new long[80];
        ids[0]=101;
        for(int i=0;i<x.length();i++) ids[i+1]=vocab[x.charAt(i)];
        ids[x.length()+1]=102;
        return ids;
    }
    static Hint classify(float[] logits) {
        if(logits.length!=3) return Hint.NONE;
        double max=Math.max(logits[0],Math.max(logits[1],logits[2]));
        double n=Math.exp(logits[0]-max),a=Math.exp(logits[1]-max),f=Math.exp(logits[2]-max);
        double total=n+a+f;
        if(!((a+f)/total>=STRICT)) return Hint.NONE;
        if(f/total>=.90) return Hint.FRAUD;
        if(a/total>=.90) return Hint.AD;
        return Hint.NONE;
    }
}
