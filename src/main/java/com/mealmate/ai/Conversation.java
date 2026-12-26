package com.mealmate.ai;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mealmate.repository.Db;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;

@Service
class Conversation {
    private final Db db;
    private final Proposals proposals;
    Conversation(Db db,Proposals proposals) { this.db=db; this.proposals=proposals; }

    record Turn(String message,ObjectNode result) {}

    List<Turn> history(int uid,int limit) {
        List<Turn> turns=new ArrayList<>();
        for (var row:db.rows("""
            SELECT m.prompt,m.result,IF(p.status='pending' AND p.expires_at<=NOW(),'expired',p.status) decision
            FROM ai_message m LEFT JOIN ai_proposal p ON p.proposal_id=m.proposal_id AND p.user_id=m.user_id
            WHERE m.user_id=? AND m.created_at>NOW()-INTERVAL 30 DAY ORDER BY m.message_id DESC LIMIT ?
            """,uid,limit)) {
            var data=(ObjectNode)proposals.decode(row.get("result").toString());
            if (!"pending".equals(row.get("decision"))) data.remove("proposalId");
            if (row.get("decision")!=null) data.put("decision",row.get("decision").toString());
            turns.add(new Turn(row.get("prompt").toString(),data));
        }
        Collections.reverse(turns);
        return turns;
    }

    List<Map<String,String>> context(int uid) {
        List<Map<String,String>> context=new ArrayList<>();
        for (var turn:history(uid,4)) {
            var result=turn.result();
            String reply=result.path("answer").asText();
            reply=reply.substring(0,Math.min(800,reply.length()));
            if (result.has("plan")) {
                List<Object> slots=new ArrayList<>();
                for(var m:result.path("plan").path("meals"))
                    slots.add(List.of(m.path("date"),m.path("type"),m.path("recipeId"),m.path("title"),m.path("planId")));
                String summary=proposals.encode(Map.of("filtersAndInputs",result.path("planInput"),
                    "dateTypeRecipeTitlePlanId",slots,"status",result.path("decision").asText("preview")));
                if (summary.length()<7500) reply+="\nPrevious plan data: "+summary;
            }
            context.add(Map.of("role","user","content",turn.message()));
            context.add(Map.of("role","assistant","content",reply));
        }
        return context;
    }

    @Transactional
    public void save(int uid,String prompt,Map<String,Object> data) {
        if (data.containsKey("plan")) {
            db.update("""
                UPDATE ai_proposal SET status='cancelled' WHERE user_id=? AND status='pending'
                AND JSON_CONTAINS_PATH(payload,'one','$.plan')
                """,uid);
        }
        proposals.offer(uid,data);
        db.update("INSERT INTO ai_message(user_id,prompt,result,proposal_id) VALUES(?,?,?,?)",
            uid,prompt,proposals.encode(data),data.get("proposalId"));
    }

    @Transactional
    public void clear(int uid) {
        db.update("DELETE FROM ai_message WHERE user_id=?",uid);
        db.update("DELETE FROM ai_proposal WHERE user_id=?",uid);
    }

    @Scheduled(fixedDelay=3600000,initialDelay=3600000)
    @Transactional
    public void expire() {
        db.update("DELETE FROM ai_message WHERE created_at<=NOW()-INTERVAL 30 DAY");
        db.update("DELETE FROM ai_proposal WHERE expires_at<=NOW()-INTERVAL 30 DAY");
    }
}
