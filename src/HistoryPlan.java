package cn.oneuiplus.sms;

import java.util.*;
import static cn.oneuiplus.sms.AiMode.Block;

/** One transition per changed message. No addresses, bodies or predictions in the undo log. */
final class HistoryPlan {
    final Map<String,Change> changes=new LinkedHashMap<>();
    int scanned, skipped, marketing, fraud, restored;

    static final class Change {
        final String id;
        final Block before,after;
        Change(String id,Block before,Block after){
            this.id=id;this.before=before;this.after=after;
        }
        String reverse(){
            return id+":"+after.name()+":"+before.name();
        }
        boolean applies(Map<String,?> prefs){
            return !manualOrHidden(prefs,id)&&current(prefs,id)==before;
        }
    }

    static Block current(Map<String,?> prefs,String id){
        return Block.saved((String)prefs.get(AiMode.key(id)));
    }
    static boolean manualOrHidden(Map<String,?> prefs,String id){
        // A manual restore is represented by a present false, not by a missing key.
        return prefs.containsKey("protected:"+id)||prefs.containsKey("box:"+id)||prefs.containsKey(Features.binKey(id));
    }
    static boolean eligible(Map<String,?> prefs,String id,Rules.Hit hit,boolean locked){
        return !locked&&hit.aiCandidate&&!manualOrHidden(prefs,id);
    }
    void add(String id,Block before,Block after){
        // Already blocked in both modes? Keep the original reason and don't count it twice.
        if((before==Block.NONE)==(after==Block.NONE)||changes.containsKey(id))return;
        changes.put(id,new Change(id,before,after));
        if(after==Block.NONE)restored++;
        else if(after==Block.SCAM)fraud++;
        else marketing++;
    }
    Set<String> undo(){
        Set<String> entries=new HashSet<>();
        for(Change change:changes.values())entries.add(change.reverse());
        return entries;
    }
    static HistoryPlan decode(Set<String> entries,boolean demo){
        HistoryPlan p=new HistoryPlan();
        for(String s:entries){
            String[] fields=s.split(":",-1);
            if(fields.length!=3||!fields[0].matches(demo?"demo[0-9]+|demo_sf|sample_ai[0-9]+":"[0-9]+_[0-9]+"))
                throw new IllegalArgumentException("Invalid history entry");
            p.add(fields[0],Block.valueOf(fields[1]),Block.valueOf(fields[2]));
        }
        return p;
    }
}
