package com.mealmate.web;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mealmate.config.MealPrincipal;
import com.mealmate.service.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;

@ControllerAdvice(assignableTypes=PageController.class)
public class PageAdvice {
    private final Accounts accounts; private final ObjectMapper json;
    public PageAdvice(Accounts a,ObjectMapper json){this.accounts=a;this.json=json;}
    @ModelAttribute
    public void layout(@AuthenticationPrincipal MealPrincipal principal,HttpServletRequest req,Model model){
        var user=principal==null?null:principal.account();
        model.addAttribute("user",user);
        model.addAttribute("demo",accounts.demo());
        model.addAttribute("today",java.time.LocalDate.now());
        model.addAttribute("nav",List.of(
            List.of("/pantry","Pantry","pantry"),List.of("/recipes","Recipes","recipes"),
            List.of("/use-first","Use it first","flame"),List.of("/week","Weekly plan","calendar"),
            List.of("/lists","Grocery lists","cart"),List.of("/stores","Stores & prices","store"),
            List.of("/waste","Waste insights","chart"),List.of("/ingredients","Ingredients","box"),
            List.of("/security-demo","Security demo","shield")));
        try{
            var flash=org.springframework.web.servlet.support.RequestContextUtils.getInputFlashMap(req);
            Object message=flash==null?null:flash.get("message");
            model.addAttribute("flashJson",message==null?"[]":json.writeValueAsString(List.of(List.of(flash.containsKey("messageType")?flash.get("messageType"):"ok",message))));
        }catch(Exception e){model.addAttribute("flashJson","[]");}
    }
}
