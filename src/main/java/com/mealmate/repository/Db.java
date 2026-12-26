package com.mealmate.repository;
import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class Db {
    private final JdbcTemplate jdbc;
    public Db(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public List<Map<String,Object>> rows(String sql,Object... args){return jdbc.queryForList(sql,args);}
    public Map<String,Object> one(String sql,Object... args){return rows(sql,args).stream().findFirst().orElse(null);}
    public int update(String sql,Object... args){return jdbc.update(sql,args);}
    public int insert(String sql,Object... args){
        var key=new GeneratedKeyHolder();
        jdbc.update(c->{var st=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);for(int i=0;i<args.length;i++)st.setObject(i+1,args[i]);return st;},key);
        return Objects.requireNonNull(key.getKey()).intValue();
    }
    // OUT parameter is bound to the same connection, never to a pooled session variable.
    public Integer callInt(String sql,Object... args){
        return jdbc.execute((ConnectionCallback<Integer>) c->{
            try(CallableStatement s=c.prepareCall(sql)){
                for(int i=0;i<args.length;i++)s.setObject(i+1,args[i]);
                int out=args.length+1;s.registerOutParameter(out,Types.INTEGER);
                boolean results=s.execute();
                while(results || s.getUpdateCount()!=-1) {if(results){try(var rs=s.getResultSet()){while(rs.next()){} }} results=s.getMoreResults();}
                int value=s.getInt(out);return s.wasNull()?null:value;
            }
        });
    }
}
