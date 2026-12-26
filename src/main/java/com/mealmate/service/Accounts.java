package com.mealmate.service;
import com.mealmate.repository.Db;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.mealmate.service.Inputs.*;
@Service
public class Accounts {
    private final Db db; private final PasswordEncoder encoder; private final boolean demo;
    private final String dummyHash;
    public Accounts(Db db,PasswordEncoder encoder,@Value("${mealmate.demo:false}") boolean demo){this.db=db;this.encoder=encoder;this.demo=demo;dummyHash=encoder.encode(UUID.randomUUID().toString());}
    public boolean demo(){return demo;}
    // Return null on failure so audit and lockout updates commit.
    @Transactional
    public UserAccount authenticate(String email,String password){
        email=email==null?"":email.strip().toLowerCase(Locale.ROOT);
        if(email.length()>150)email=email.substring(0,150);
        var r=db.one("SELECT user_id,name,email,daily_calorie_goal,role,password_hash,failed_logins,(locked_until > NOW()) AS locked,(locked_until IS NOT NULL AND locked_until <= NOW()) AS lock_expired FROM user WHERE email=? FOR UPDATE",email);
        String hash=r!=null&&r.get("password_hash")!=null?r.get("password_hash").toString():dummyHash;
        boolean match=password!=null&&password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=72&&encoder.matches(password,hash);
        boolean allowed=r!=null&&r.get("password_hash")!=null&&!yes(r.get("locked"))&&match&&(demo||(!demoEmail(email)&&!"Pantry#2026".equals(password)));
        Integer uid=r==null?null:number(r.get("user_id"));
        if(allowed)db.update("UPDATE user SET failed_logins=0,locked_until=NULL WHERE user_id=?",uid);
        else if(r!=null&&!yes(r.get("locked"))){
            int fails=(yes(r.get("lock_expired"))?0:number(r.get("failed_logins")))+1;
            db.update("UPDATE user SET failed_logins=?,locked_until=IF(? >= 5,NOW()+INTERVAL 5 MINUTE,NULL) WHERE user_id=?",fails,fails,uid);
        }
        db.update("INSERT INTO login_log(user_id,email_tried,success) VALUES(?,?,?)",uid,email,allowed);
        return allowed?account(r):null;
    }
    public static boolean demoEmail(String email){return email.toLowerCase(Locale.ROOT).matches("demo\\.(admin|[1-6])@mealmate\\.test");}
    public UserAccount register(String name,String email,String password,String goal){
        name=text(name,100);email=text(email,150).toLowerCase(Locale.ROOT);
        if(!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")||demoEmail(email))throw new IllegalArgumentException("Enter a valid non-demo e-mail.");
        if(password==null||password.length()<8||"Pantry#2026".equals(password)||password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)throw new IllegalArgumentException("Password must contain at least 8 characters and at most 72 UTF-8 bytes.");
        int g=range(goal,1,10000);
        int id=db.insert("INSERT INTO user(name,email,daily_calorie_goal,password_hash) VALUES(?,?,?,?)",name,email,g,encoder.encode(password));
        return new UserAccount(id,name,email,g,false);
    }
    public static UserAccount account(Map<String,Object> r){return new UserAccount(number(r.get("user_id")),r.get("name").toString(),r.get("email").toString(),number(r.get("daily_calorie_goal")),"admin".equals(r.get("role")));}
    public List<Map<String,Object>> adminUsers(){return db.rows("SELECT user_id,name,email,role,failed_logins,(locked_until>NOW()) AS locked FROM user ORDER BY role DESC,name");}
    public List<Map<String,Object>> loginLog(){return db.rows("SELECT attempted_at,email_tried,success FROM login_log ORDER BY login_id DESC LIMIT 15");}
}
