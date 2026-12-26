package com.mealmate;
import com.mealmate.service.Accounts;
import com.mealmate.repository.Db;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
class AccountsTest {
    @Test void demoAccountDeniedWithoutDevProfile(){
        Db db=mock(Db.class); var enc=new BCryptPasswordEncoder(4);var acc=new Accounts(db,enc,false);
        when(db.one(anyString(),eq("demo.1@mealmate.test"))).thenReturn(Map.of("user_id",1,"name","Demo","email","demo.1@mealmate.test","daily_calorie_goal",2000,"role","user","password_hash",enc.encode("Pantry#2026"),"failed_logins",0,"locked",false));
        assertNull(acc.authenticate("demo.1@mealmate.test","Pantry#2026"));
    }
    @Test void registerRejectsWeakPasswordAndReservedEmail(){var acc=new Accounts(mock(Db.class),new BCryptPasswordEncoder(4),false);assertThrows(IllegalArgumentException.class,()->acc.register("Name","person@example.test","short","2000"));assertThrows(IllegalArgumentException.class,()->acc.register("Name","demo.admin@mealmate.test","longSecret","2000"));}
}
