package org.example;

import net.hypixel.api.reply.skyblock.SkyBlockBazaarReply;

import java.util.List;

public class Item{
    public String name;
    public List<SkyBlockBazaarReply.Product.Summary> buySum;
    public List<SkyBlockBazaarReply.Product.Summary> sellSum;
    public double sellPrice;
    public double buyPrice;
    public long sellVolume;
    public long buyVolume;
    public long sellMovingWeek;
    public long buyMovingWeek;
    public double profit;
    public double profitPerHour;
    public double marginPercent;
    public double profitPerCoin;

    public Item(String name, SkyBlockBazaarReply.Product product){
        SkyBlockBazaarReply.Product.Status status = product.getQuickStatus();

        this.name = getName(name);

        buySum = product.getBuySummary();
        sellSum = product.getSellSummary();

        if(buySum.isEmpty() || sellSum.isEmpty()) return;//No sales : no need for info

        sellPrice = product.getSellSummary().getFirst().getPricePerUnit();
        buyPrice =  product.getBuySummary().getFirst().getPricePerUnit();

        sellVolume = status.getSellVolume();
        buyVolume = status.getBuyVolume();

        sellMovingWeek = status.getSellMovingWeek();
        buyMovingWeek = status.getBuyMovingWeek();

        double taxMultiplier = 1;
        double tax = 0.01125 * taxMultiplier;

        profit = (buyPrice * (1 - tax)) - sellPrice;

        profitPerHour = (Math.min(buyMovingWeek, sellMovingWeek) / 168.0) * profit;
        this.marginPercent = (profit / buyPrice) * 100.0;
        this.profitPerCoin = profit / buyPrice;
    }

    public boolean goodMargins() {

        double margin = profit;

        boolean highVolume = sellMovingWeek > 5000 && buyMovingWeek > 5000;
        boolean mediumVolume = sellMovingWeek > 1000 && buyMovingWeek > 1000;

        boolean highVolumeMargin = margin > 50_000;
        boolean mediumVolumeMargin = margin > 500_000;

        boolean reasonableMargin = margin > 0 && margin < sellPrice * 0.5;

        return reasonableMargin &&
                ((highVolume && highVolumeMargin) ||
                        (mediumVolume && mediumVolumeMargin));
    }

    public boolean goodProfitPerHour() {
        boolean goodPph = profitPerHour > 1_000_000;

        boolean enoughVolume = buyMovingWeek > 20_000 && sellMovingWeek > 20_000;

        boolean notTooExpensive = buyPrice < 50_000_000; // allow more expensive items

        return goodPph && enoughVolume && notTooExpensive;
    }

    public double score() {

        double matchedVolume = Math.min(buyVolume, sellVolume);

        // Core component scores
        double profitScore = Math.tanh(profit / 1_000_000.0) * 100;
        double marginScore = Math.tanh(marginPercent / 20.0) * 100;
        double liquidityScore = Math.tanh(matchedVolume / 50_000.0) * 100;
        double velocityScore = Math.tanh(Math.min(buyMovingWeek, sellMovingWeek) / 100_000.0) * 100;
        double efficiencyScore = Math.tanh((profit / buyPrice) / 0.05) * 50;

        // Weighted combination
        double total =
                0.40 * profitScore +
                        0.25 * marginScore +
                        0.20 * liquidityScore +
                        0.10 * velocityScore +
                        0.05 * efficiencyScore;

        // Soft penalties
        double lowVolumePenalty = Math.tanh(matchedVolume / 100.0);
        double pricePenalty = Math.tanh(buyPrice / 200_000.0);

        total *= lowVolumePenalty;
        total *= pricePenalty;

        return total;
    }

    public boolean goodScore() {
        // require a moderate score to be considered good; avoids flooding with low-price junk
        return score() > 8.0; // threshold can be tuned
    }

    public String getName(String item){
        String[] words = item.toLowerCase().split("_");
        StringBuilder result = new StringBuilder();
        String endWord = "";
        for (String word : words) {
            if(word.equalsIgnoreCase("enchantment") || word.equalsIgnoreCase("ultimate")) continue;
            if(word.equalsIgnoreCase("shard")) {
                endWord = "shard";
                continue;
            } else if(word.equalsIgnoreCase("essence")) {
                endWord = "essence";
                continue;
            }else if(word.equalsIgnoreCase("recombobulator")) {
                result.append("Recombobulator 3000");
                break;
            }
            if(isNumeric(word)) {
                result.append(intToRoman(word));
                continue;
            }
            result.append(Character.toTitleCase(word.charAt(0)))
                    .append(word.substring(1))
                    .append(" ");
        }
        if (!endWord.isEmpty()) result.append(Character.toTitleCase(endWord.charAt(0)))
                .append(endWord.substring(1));
        return name = result.toString().trim();
    }
    public static boolean isNumeric(String str) {
        try {
            Integer.parseInt(str);
            return true;
        } catch(NumberFormatException e){
            return false;
        }
    }
    public static String intToRoman(String number) {
        StringBuilder sb = new StringBuilder();
        String[] romans = new String[] { "M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I" };
        int[] values = new int[] { 1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1 };

        int num = -1;
        try {
            num = Integer.parseInt(number);
        } catch(NumberFormatException e){
            System.err.println("NumberFormatException: " + number);
        }

        for (int i = 0; i < values.length; i++) {
            while (num >= values[i]) {
                sb.append(romans[i]);
                num -= values[i];
            }
        }
        return sb.toString();
    }
}