package com.taskflow.service;

import static com.taskflow.dto.JsonFields.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.dto.JsonFields;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettingService {
    private static final List<String> FIELDS=List.of("reminderEnabled","todayReminderEnabled","dueSoonReminderEnabled","overdueReminderEnabled","defaultTaskView");
    private static final List<String> COLUMNS=List.of("reminder_enabled","today_reminder_enabled","due_soon_reminder_enabled","overdue_reminder_enabled","default_task_view");
    private final JdbcTemplate jdbc;
    public SettingService(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public Map<String,Object> get(long user) { return read(user,false); }
    private Map<String,Object> read(long user,boolean lock) {
        var row=jdbc.queryForMap("SELECT * FROM user_setting WHERE user_id=?"+(lock?" FOR UPDATE":""),user);
        Map<String,Object> result=new LinkedHashMap<>();
        for(int i=0;i<5;i++) { Object value=row.get(COLUMNS.get(i)); result.put(FIELDS.get(i),i==4?value:value instanceof Boolean b?b:((Number)value).intValue()==1); }
        return result;
    }
    @Transactional
    public Map<String,Object> update(long user,JsonNode body) {
        JsonFields fields=new JsonFields(body,Set.copyOf(FIELDS));
        Map<String,Object> values=read(user,true);
        for(int i=0;i<5;i++) {
            String name=FIELDS.get(i);
            if(!fields.has(name)) continue;
            if(i==4) values.put(name,oneOf(fields.text(name,null,false,20),Set.of("LIST","BOARD"),name));
            else { if(!body.get(name).isBoolean()) throw bad(name+" 必须为布尔值"); values.put(name,body.get(name).booleanValue()); }
        }
        if(body.isEmpty()) return values;
        jdbc.update("UPDATE user_setting SET reminder_enabled=?,today_reminder_enabled=?,due_soon_reminder_enabled=?,overdue_reminder_enabled=?,default_task_view=? WHERE user_id=?",
                values.get(FIELDS.get(0)),values.get(FIELDS.get(1)),values.get(FIELDS.get(2)),values.get(FIELDS.get(3)),values.get(FIELDS.get(4)),user);
        // All reminder writers acquire the user's setting row before task/reminder rows.
        // Enabling only changes settings: cancelled records are never restored here.
        if(!(boolean)values.get("reminderEnabled")) jdbc.update("UPDATE task_reminder SET status='CANCELLED' WHERE user_id=? AND status='PENDING'",user);
        else for(int i=1;i<4;i++) if(!(boolean)values.get(FIELDS.get(i)))
            jdbc.update("UPDATE task_reminder SET status='CANCELLED' WHERE user_id=? AND status='PENDING' AND reminder_type=?",user,List.of("TODAY","DUE_SOON","OVERDUE").get(i-1));
        return values;
    }
}
