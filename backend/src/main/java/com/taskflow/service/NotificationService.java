package com.taskflow.service;

import com.taskflow.common.*;
import com.taskflow.common.exception.BusinessException;
import com.taskflow.vo.NotificationVO;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.taskflow.dto.JsonFields.bad;

@Service
public class NotificationService {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    public NotificationService(JdbcTemplate jdbc, Clock clock) { this.jdbc = jdbc; this.clock = clock; }
    @Transactional(readOnly = true)
    public PageResult<NotificationVO> list(long user, Map<String,String> query) {
        int page = TaskService.integer(query,"page",1,1,Integer.MAX_VALUE);
        int size = TaskService.integer(query,"pageSize",10,1,50);
        String where = " WHERE user_id=?";
        var args = new ArrayList<Object>(); args.add(user);
        if(query.containsKey("isRead")) {
            String value=query.get("isRead");
            if (!Set.of("true","false","0","1").contains(value)) throw bad("isRead 无效");
            where += " AND is_read=?"; args.add(Set.of("true","1").contains(value) ? 1 : 0);
        }
        long total=jdbc.queryForObject("SELECT COUNT(*) FROM sys_notification"+where,Long.class,args.toArray());
        args.add(size); args.add((long)(page-1)*size);
        return new PageResult<>(jdbc.query("SELECT * FROM sys_notification"+where+" ORDER BY create_time DESC,id DESC LIMIT ? OFFSET ?",NotificationService::map,args.toArray()),total,page,size);
    }
    public long unread(long user) { return jdbc.queryForObject("SELECT COUNT(*) FROM sys_notification WHERE user_id=? AND is_read=0",Long.class,user); }
    public List<NotificationVO> latest(long user) {
        return jdbc.query("SELECT * FROM sys_notification WHERE user_id=? ORDER BY create_time DESC,id DESC LIMIT 3",NotificationService::map,user);
    }
    public NotificationVO get(long user,long id) {
        record Owned(long userId, NotificationVO notification) {}
        var rows=jdbc.query("SELECT * FROM sys_notification WHERE id=?",
                (rs,n) -> new Owned(rs.getLong("user_id"),map(rs,n)),id);
        if(rows.isEmpty()) throw new BusinessException(ErrorCode.NOT_FOUND);
        if(rows.get(0).userId()!=user) throw new BusinessException(ErrorCode.FORBIDDEN);
        return rows.get(0).notification();
    }
    @Transactional
    public void read(long user,long id) {
        get(user,id);
        jdbc.update("UPDATE sys_notification SET is_read=1,read_time=? WHERE id=? AND user_id=? AND is_read=0",LocalDateTime.now(clock).withNano(0),id,user);
    }
    @Transactional
    public int readAll(long user) {
        return jdbc.update("UPDATE sys_notification SET is_read=1,read_time=? WHERE user_id=? AND is_read=0",LocalDateTime.now(clock).withNano(0),user);
    }
    private static NotificationVO map(ResultSet rs,int n) throws SQLException {
        return new NotificationVO(rs.getLong("id"),rs.getObject("task_id",Long.class),rs.getString("type"),rs.getString("title"),rs.getString("content"),rs.getBoolean("is_read"),rs.getObject("read_time",LocalDateTime.class),rs.getObject("create_time",LocalDateTime.class));
    }
}
