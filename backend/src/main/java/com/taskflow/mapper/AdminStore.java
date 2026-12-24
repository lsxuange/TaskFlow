package com.taskflow.mapper;

import com.taskflow.vo.UserVO;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AdminStore {
    private static final String FIELDS = "id,username,nickname,avatar,role,status,create_time";
    private final JdbcTemplate jdbc;
    public AdminStore(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static UserVO user(ResultSet rs, int row) throws SQLException {
        return new UserVO(rs.getLong("id"), rs.getString("username"), rs.getString("nickname"),
                rs.getString("avatar"), rs.getString("role"), rs.getInt("status"),
                rs.getTimestamp("create_time").toLocalDateTime());
    }
    public UserVO find(long id) {
        var rows = jdbc.query("SELECT " + FIELDS + " FROM sys_user WHERE id=?", AdminStore::user, id);
        return rows.isEmpty() ? null : rows.get(0);
    }
    public List<UserVO> list(String where, List<Object> args, int limit, long offset) {
        var params = new ArrayList<>(args); params.add(limit); params.add(offset);
        return jdbc.query("SELECT " + FIELDS + " FROM sys_user" + where
                + " ORDER BY create_time DESC,id DESC LIMIT ? OFFSET ?", AdminStore::user, params.toArray());
    }
    public long count(String where, List<Object> args) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM sys_user" + where, Long.class, args.toArray());
    }
    public void status(long id, int status) { jdbc.update("UPDATE sys_user SET status=? WHERE id=?", status, id); }
    public Map<String, Object> statistics() {
        return jdbc.queryForMap("SELECT COUNT(*) userTotal,COALESCE(SUM(status=1),0) userEnabledCount,"
                + "COALESCE(SUM(status=0),0) userDisabledCount,"
                + "(SELECT COUNT(*) FROM task) taskTotalCount,(SELECT COUNT(*) FROM review) reviewTotalCount FROM sys_user");
    }
}
