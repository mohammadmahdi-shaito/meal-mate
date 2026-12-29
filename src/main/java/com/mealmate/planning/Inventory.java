package com.mealmate.planning;

import java.math.*;
import java.time.LocalDate;
import java.util.*;
import static com.mealmate.service.Inputs.number;
import static java.math.BigDecimal.ZERO;
import static java.math.RoundingMode.HALF_UP;

/** One simulation per proposal. Amounts are always in the ingredient's base unit. */
public class Inventory {
    private record Batch(int id,int ingredient,LocalDate expiry) {}
    private record Swap(int id, BigDecimal ratio, String name, String unit) {}
    public record Use(int ingredientId,String name,BigDecimal quantity,String unit) {}
    public record Need(int ingredientId,String name,String unit,BigDecimal required,BigDecimal fromPantry,
                       List<Use> swaps, BigDecimal missing) {}
    private final NavigableMap<Batch,BigDecimal> stock;
    private final Map<Integer,List<Swap>> swaps;
    private final Map<Integer,Use> shopping;
    private int rescued;

    public Inventory(List<Map<String,Object>> pantry,List<Map<String,Object>> substitutes) {
        stock = new TreeMap<>(Comparator.comparing(Batch::expiry,Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparingInt(Batch::id));
        swaps = new HashMap<>();
        shopping = new TreeMap<>();
        for (var row : pantry) {
            Object date = row.get("expiry_date");
            stock.put(new Batch(number(row.get("pantry_item_id")),number(row.get("ingredient_id")),
                date==null ? null : LocalDate.parse(date.toString())),new BigDecimal(row.get("quantity").toString()));
        }
        for (var row : substitutes) {
            swaps.computeIfAbsent(number(row.get("ingredient_id")),k->new ArrayList<>()).add(
                new Swap(number(row.get("substitute_id")), new BigDecimal(row.get("ratio").toString()),
                row.get("name").toString(),row.get("base_unit").toString()));
        }
        swaps.values().forEach(list -> list.sort(Comparator.comparing(Swap::ratio).thenComparingInt(Swap::id)));
    }

    public Inventory(Inventory source) {
        stock = new TreeMap<>(source.stock);
        swaps = source.swaps;
        shopping = new TreeMap<>(source.shopping);
        rescued = source.rescued;
    }

    private BigDecimal take(int ingredient,BigDecimal amount,LocalDate date) {
        BigDecimal left = amount;
        for (var entry : stock.entrySet()) {
            Batch batch = entry.getKey();
            if (batch.ingredient!=ingredient || entry.getValue().signum()==0 ||
                batch.expiry!=null && batch.expiry.isBefore(date)) continue;
            var used = left.min(entry.getValue());
            if (used.signum()>0 && batch.expiry!=null && !batch.expiry.isAfter(date.plusDays(3))) rescued++;
            entry.setValue(entry.getValue().subtract(used));
            left = left.subtract(used);
            if (left.signum()==0) break;
        }
        return amount.subtract(left);
    }

    public Need allocate(LocalDate date,int ingredient,String name,String unit,BigDecimal base,
                         int servings,int baseServings,boolean allowSwaps) {
        var required = base.multiply(BigDecimal.valueOf(servings)).divide(BigDecimal.valueOf(baseServings),2,HALF_UP);
        var direct = take(ingredient,required,date);
        var left = required.subtract(direct);
        List<Use> used = new ArrayList<>();
        if (allowSwaps) for (var swap : swaps.getOrDefault(ingredient,List.of())) {
            if (left.signum()==0) break;
            var target = left.multiply(swap.ratio).setScale(2,HALF_UP);
            if (target.signum()==0) continue;
            var amount = take(swap.id,target,date);
            if (amount.signum()==0) continue;
            used.add(new Use(swap.id,swap.name,amount,swap.unit));
            left = target.subtract(amount).divide(swap.ratio,2,HALF_UP);
        }
        if (left.signum()>0) shopping.merge(ingredient,new Use(ingredient,name,left,unit),
            (a,b)->new Use(ingredient,name,a.quantity.add(b.quantity),unit));
        return new Need(ingredient,name,unit,required,direct,used,left);
    }

    public List<Use> shopping() { return List.copyOf(shopping.values()); }
    public int rescued() { return rescued; }
}
