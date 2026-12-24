package com.taskflow.service;

import static com.taskflow.dto.JsonFields.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.*;
import com.taskflow.common.exception.BusinessException;
import com.taskflow.dto.JsonFields;
import com.taskflow.mapper.ReviewBriefMapper;
import com.taskflow.mapper.TaskStore;
import com.taskflow.vo.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {
    private static final Set<String> TYPES = Set.of("DAILY", "TASK");
    private static final List<String> TEXT = List.of("achievements", "actualResult", "problems", "lessons", "improvementPlan", "background", "targetResult");
    private static final List<String> COLUMNS = List.of("achievements", "actual_result", "problems", "lessons", "improvement_plan", "background", "target_result");
    private static final Set<String> FIELDS = Set.of("reviewType", "reviewDate", "title", "taskId", "achievements", "actualResult", "problems", "lessons", "improvementPlan", "background", "targetResult");
    private static final String SELECT = "SELECT r.*,t.title task_title FROM review r LEFT JOIN task t ON t.id=r.task_id AND t.user_id=r.user_id ";
    private final JdbcTemplate jdbc;
    private final TaskStore tasks;
    public ReviewService(JdbcTemplate jdbc, TaskStore tasks) { this.jdbc = jdbc; this.tasks = tasks; }

    @Transactional(readOnly = true)
    public PageResult<ReviewBriefVO> list(long user, Map<String,String> query) {
        int page = TaskService.integer(query,"page",1,1,Integer.MAX_VALUE);
        int size = TaskService.integer(query,"pageSize",10,1,50);
        StringBuilder where = new StringBuilder("WHERE r.user_id=?");
        var args = new ArrayList<Object>(); args.add(user);
        if(query.containsKey("reviewType")) { where.append(" AND r.review_type=?"); args.add(oneOf(query.get("reviewType"),TYPES,"reviewType")); }
        LocalDate start=date(query.get("startDate")), end=date(query.get("endDate"));
        if(start!=null&&end!=null&&start.isAfter(end)) throw bad("开始日期不能晚于结束日期");
        if(start!=null) { where.append(" AND r.review_date>=?"); args.add(start); }
        if(end!=null) { where.append(" AND r.review_date<=?"); args.add(end); }
        String keyword=query.get("keyword");
        if(keyword!=null&&!keyword.isBlank()) {
            if(keyword.length()>200) throw bad("关键词过长");
            String pattern="%"+keyword.replace("!","!!").replace("%","!%").replace("_","!_")+"%";
            var fields=new ArrayList<>(COLUMNS); fields.add("title");
            var clauses=new ArrayList<String>();
            for(String field:fields) { clauses.add("r."+field+" LIKE ? ESCAPE '!'"); args.add(pattern); }
            where.append(" AND (").append(String.join(" OR ",clauses)).append(")");
        }
        long total=jdbc.queryForObject("SELECT COUNT(*) FROM review r "+where,Long.class,args.toArray());
        args.add(size); args.add((long)(page-1)*size);
        return new PageResult<>(jdbc.query(SELECT+where+" ORDER BY r.review_date DESC,r.create_time DESC,r.id DESC LIMIT ? OFFSET ?",new ReviewBriefMapper(),args.toArray()),total,page,size);
    }

    public ReviewDetailVO get(long user,long id) { return require(user,id,false); }
    public ReviewDetailVO daily(long user,String value) {
        LocalDate day=requiredDate(value);
        var rows=jdbc.query(SELECT+"WHERE r.user_id=? AND r.review_type='DAILY' AND r.review_date=?",ReviewService::map,user,day);
        return rows.isEmpty()?null:rows.get(0);
    }
    @Transactional(readOnly = true)
    public ReviewTasksVO related(long user,String value) {
        LocalDate day=requiredDate(value);
        return new ReviewTasksVO(taskList(user,"t.plan_date=?",day),
                taskList(user,"t.complete_time>=? AND t.complete_time<?",day.atStartOfDay(),day.plusDays(1).atStartOfDay()),
                taskList(user,"t.plan_date=? AND t.status<>'DONE'",day),
                taskList(user,"t.create_time>=? AND t.create_time<?",day.atStartOfDay(),day.plusDays(1).atStartOfDay()));
    }
    private List<TaskVO> taskList(long user,String condition,Object... values) {
        var args=new ArrayList<Object>();args.add(user);args.addAll(Arrays.asList(values));
        return jdbc.query(TaskStore.SELECT_TASK+"WHERE t.user_id=? AND "+condition+TaskStore.ORDER_TASK,TaskStore::task,args.toArray());
    }

    @Transactional
    public ReviewDetailVO create(long user,JsonNode body) {
        ReviewDetailVO value=merge(user,null,body);
        var args=values(value); args.add(0,user);
        var key=new GeneratedKeyHolder();
        try {
            jdbc.update(connection->{var ps=connection.prepareStatement("INSERT INTO review (user_id,review_type,review_date,title,task_id,"+String.join(",",COLUMNS)+") VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS);
                for(int i=0;i<args.size();i++)ps.setObject(i+1,args.get(i));return ps;},key);
        } catch(DuplicateKeyException ex) { throw conflict(); }
        return require(user,Objects.requireNonNull(key.getKey()).longValue(),false);
    }
    @Transactional
    public ReviewDetailVO update(long user,long id,JsonNode body) {
        ReviewDetailVO value=merge(user,require(user,id,true),body);
        var args=values(value); args.add(id); args.add(user);
        try { jdbc.update("UPDATE review SET review_type=?,review_date=?,title=?,task_id=?,achievements=?,actual_result=?,problems=?,lessons=?,improvement_plan=?,background=?,target_result=? WHERE id=? AND user_id=?",args.toArray()); }
        catch(DuplicateKeyException ex) { throw conflict(); }
        return require(user,id,false);
    }
    @Transactional
    public void delete(long user,long id) { require(user,id,true);jdbc.update("DELETE FROM review WHERE id=? AND user_id=?",id,user); }

    private ReviewDetailVO merge(long user,ReviewDetailVO old,JsonNode body) {
        JsonFields f=new JsonFields(body,FIELDS);
        String type=oneOf(f.text("reviewType",old==null?null:old.reviewType(),false,20),TYPES,"reviewType");
        if(old!=null&&!type.equals(old.reviewType()))throw bad("复盘类型不可修改");
        LocalDate day=f.date("reviewDate",old==null?null:old.reviewDate());
        if(day==null)throw bad("请选择复盘日期");
        String title=f.text("title",old==null?null:old.title(),true,200);
        Long task=f.id("taskId",old==null?null:old.taskId());
        if("TASK".equals(type)&&(title==null||title.isBlank()))throw bad("请输入复盘标题");
        String[] previous=old==null?new String[7]:new String[]{old.achievements(),old.actualResult(),old.problems(),old.lessons(),old.improvementPlan(),old.background(),old.targetResult()};
        String[] text=new String[7];
        for(int i=0;i<TEXT.size();i++)text[i]=f.text(TEXT.get(i),previous[i],true,2000);
        if("DAILY".equals(type)&&(task!=null||nonempty(text[5])||nonempty(text[6])))throw bad("每日复盘不使用关联任务、背景或目标结果");
        if(task!=null) {
            var owned=tasks.find(task,true);
            if(owned==null||owned.userId()!=user)throw bad("关联任务不存在或不属于当前用户");
        }
        return new ReviewDetailVO(old==null?null:old.id(),type,title,null,day,task,null,null,null,text[0],text[1],text[2],text[3],text[4],text[5],text[6]);
    }
    private static boolean nonempty(String text) { return text!=null&&!text.isEmpty(); }
    private static ArrayList<Object> values(ReviewDetailVO v) {
        return new ArrayList<>(Arrays.asList(v.reviewType(),v.reviewDate(),v.title(),v.taskId(),v.achievements(),v.actualResult(),v.problems(),v.lessons(),v.improvementPlan(),v.background(),v.targetResult()));
    }
    private ReviewDetailVO require(long user,long id,boolean lock) {
        if(lock)jdbc.queryForList("SELECT id FROM review WHERE id=? FOR UPDATE",id);
        var owners=jdbc.queryForList("SELECT user_id FROM review WHERE id=?",Long.class,id);
        if(owners.isEmpty())throw new BusinessException(ErrorCode.NOT_FOUND,"复盘不存在或已删除");
        if(owners.get(0)!=user)throw new BusinessException(ErrorCode.FORBIDDEN,"无权访问此复盘");
        return jdbc.queryForObject(SELECT+"WHERE r.id=?",ReviewService::map,id);
    }
    private static ReviewDetailVO map(ResultSet rs,int n)throws SQLException {
        var b=new ReviewBriefMapper().mapRow(rs,n);
        return new ReviewDetailVO(b.id(),b.reviewType(),b.title(),b.summary(),b.reviewDate(),b.taskId(),b.taskTitle(),b.createTime(),b.updateTime(),
                rs.getString("achievements"),rs.getString("actual_result"),rs.getString("problems"),rs.getString("lessons"),rs.getString("improvement_plan"),rs.getString("background"),rs.getString("target_result"));
    }
    private static BusinessException conflict() { return new BusinessException(ErrorCode.CONFLICT,"该日期已有每日复盘"); }
    private static LocalDate requiredDate(String value) { if(value==null)throw bad("请选择日期");return date(value); }
    private static LocalDate date(String value) {
        if(value==null)return null;
        try { var node=com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode().put("date",value);return new JsonFields(node,Set.of("date")).date("date",null); }
        catch(RuntimeException ex) { throw bad("日期格式或范围无效"); }
    }
}
