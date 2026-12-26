package com.mealmate.service;
import java.math.*;
import java.time.LocalDate;
import java.util.*;
public final class Inputs {
    private Inputs(){}
    public static String text(String s,int max){if(s==null||s.isBlank()||s.trim().length()>max)throw new IllegalArgumentException("Enter a non-empty value of at most "+max+" characters.");return s.trim();}
    public static int id(String s){return range(s,1,Integer.MAX_VALUE);}
    public static int range(String s,int min,int max){try{int n=Integer.parseInt(s);if(n>=min&&n<=max)return n;}catch(Exception ignored){}throw new IllegalArgumentException("Enter a whole number between "+min+" and "+max+".");}
    public static int optionalInt(String s,int def,int min,int max){return s==null||s.isBlank()?def:range(s,min,max);}
    public static BigDecimal quantity(String s){return decimal(s,new BigDecimal("0.01"),new BigDecimal("99999999.99"));}
    public static BigDecimal decimal(String s,BigDecimal min,BigDecimal max){try{var n=new BigDecimal(s).setScale(2,RoundingMode.HALF_UP);if(n.compareTo(min)>=0&&n.compareTo(max)<=0)return n;}catch(Exception ignored){}throw new IllegalArgumentException("Enter a valid decimal amount.");}
    public static LocalDate date(String s){try{return LocalDate.parse(s);}catch(Exception e){throw new IllegalArgumentException("Choose a valid date.");}}
    public static LocalDate optionalDate(String s){return s==null||s.isBlank()?null:date(s);}
    public static String choice(String s,String... allowed){if(s!=null&&Arrays.asList(allowed).contains(s))return s;throw new IllegalArgumentException("Choose a valid option.");}
    public static boolean yes(Object v){return v instanceof Boolean b?b:v instanceof Number n?n.intValue()!=0:v!=null&&List.of("1","true","yes","on").contains(v.toString().toLowerCase());}
    public static int number(Object v){return v instanceof Number n?n.intValue():0;}
    public static double decimal(Object v){return v instanceof Number n?n.doubleValue():0;}
}
