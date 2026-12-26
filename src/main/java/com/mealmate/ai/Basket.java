package com.mealmate.ai;

import com.mealmate.planning.Inventory.Use;
import com.mealmate.repository.Db;
import java.math.*;
import java.util.*;
import static com.mealmate.service.Inputs.number;

class Basket {
    record Price(int store, String name, BigDecimal delivery, BigDecimal pack, BigDecimal price, String source, String updated) {}
    record Line(String ingredient, Price offer, BigDecimal packs, BigDecimal cost) {}
    record Estimate(List<Line> lines, BigDecimal delivery, BigDecimal total, boolean complete) {}
    private final Map<Integer,List<Price>> prices = new HashMap<>();

    Basket(Db db) {
        for (var row : db.rows("""
            SELECT sp.*,s.name,s.delivery_fee FROM store_price sp JOIN store s USING(store_id)
            WHERE sp.in_stock ORDER BY sp.store_id
            """)) {
            prices.computeIfAbsent(number(row.get("ingredient_id")),k -> new ArrayList<>()).add(
                new Price(number(row.get("store_id")),row.get("name").toString(),(BigDecimal)row.get("delivery_fee"),
                    (BigDecimal)row.get("pack_size"),(BigDecimal)row.get("price"),row.get("source").toString(),
                    row.get("updated_on").toString()));
        }
    }

    // Compare the cheapest itemwise split with every complete single-store offer.
    Estimate quote(List<Use> items) {
        Map<Integer,List<Line>> baskets = new TreeMap<>();
        List<Line> split = new ArrayList<>();
        for (Use item : items) {
            Line best = null;
            for (var p : prices.getOrDefault(item.ingredientId(),List.of())) {
                var packs = item.quantity().divide(p.pack,0,RoundingMode.CEILING);
                var line = new Line(item.name(),p,packs,packs.multiply(p.price));
                baskets.computeIfAbsent(p.store,k->new ArrayList<>()).add(line);
                if (best==null || line.cost.compareTo(best.cost)<0) best = line;
            }
            if (best!=null) split.add(best);
        }
        Estimate result = sum(split,items.size());
        for (var lines : baskets.values()) {
            var candidate = sum(lines,items.size());
            if (candidate.complete && candidate.total.compareTo(result.total)<0) result = candidate;
        }
        return result;
    }

    private Estimate sum(List<Line> lines,int expected) {
        Map<Integer,BigDecimal> fees = new HashMap<>();
        for (var line : lines) fees.put(line.offer.store,line.offer.delivery);
        var delivery = fees.values().stream().reduce(BigDecimal.ZERO,BigDecimal::add);
        var total = lines.stream().map(Line::cost).reduce(delivery,BigDecimal::add);
        return new Estimate(lines,delivery,total,lines.size()==expected);
    }
}
