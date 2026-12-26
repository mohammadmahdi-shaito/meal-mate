package com.mealmate.web;
import java.math.*;
import java.util.*;
import org.springframework.stereotype.Component;
import com.mealmate.service.Inputs;
@Component("fmt")
public class Format {
    private final Properties icons=new Properties();
    public Format(){try(var in=getClass().getResourceAsStream("/icons.properties")){icons.load(in);}catch(Exception e){throw new IllegalStateException(e);}}
    public String icon(String name,int size){return "<svg class=\"ic\" width=\""+size+"\" height=\""+size+"\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\" stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\">"+icons.getProperty(name,"")+"</svg>";}
    public boolean yes(Object o){return Inputs.yes(o);}
    public String qty(Object o){if(o==null)return "";try{return new BigDecimal(o.toString()).setScale(2,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();}catch(Exception e){return "";}}
    public String money(Object o){return String.format(Locale.US,"$%.2f",Inputs.decimal(o));}
    public int n(Object v){return Inputs.number(v);}
    public double d(Object v){return Inputs.decimal(v);}
    public int percent(double n,double d){return d==0?0:(int)Math.round(n/d*100);}
    public int bar(double n,double d){return Math.max(0,Math.min(100,percent(n,d)));}
    public String badge(String s){return switch(s){case "expired"->"b-expired";case "expiring soon"->"b-soon";case "fresh"->"b-fresh";default->"b-none";};}
    public String statusLabel(Map<String,Object> r){String status=r.get("status").toString();int days=n(r.get("days_left"));return Character.toUpperCase(status.charAt(0))+status.substring(1)+(status.equals("expiring soon")?" · "+(days==0?"today":days+"d"):status.equals("expired")?" · "+Math.abs(days)+"d ago":"");}
    public String initials(String name){var ss=name.trim().split("\\s+");return (ss[0].substring(0,1)+(ss.length>1?ss[ss.length-1].substring(0,1):"")).toUpperCase(Locale.ROOT);}
    public String capitalize(String s){return s==null||s.isEmpty()?"":s.substring(0,1).toUpperCase(Locale.ROOT)+s.substring(1);}
}
