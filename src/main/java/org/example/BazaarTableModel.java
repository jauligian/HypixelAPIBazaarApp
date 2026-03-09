package org.example;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

class BazaarTableModel extends AbstractTableModel {

    private final String[] columnNames = {
            "Product Name", "Buy Price", "Sell Price", "Profit", "Profit / Hour", "Margin %", "Buy Volume", "Sell Volume", "Profit / Coin", "Score"
    };

    private List<Item> items = new ArrayList<>();
    private JLabel statusLabel;

    private final NumberFormat nf = NumberFormat.getInstance();

    public void setStatusLabel(JLabel label) {
        this.statusLabel = label;
    }

    public void setStatus(String text) {
        if (statusLabel != null) statusLabel.setText(text);
    }
    public Item getItemAt(int row) {
        return items.get(row);
    }

    public void updateItemsIfChanged(List<Item> newItems) {
        if (!itemsToString(items).equals(itemsToString(newItems))) {
            this.items = new ArrayList<>(newItems);
            fireTableDataChanged();
            setStatus("Last updated: " + new Date() + " | Items: " + items.size());
        } else {
            setStatus("Checked: " + new Date() + " (no change)");
        }
    }

    private String itemsToString(List<Item> list) {
        StringBuilder sb = new StringBuilder();
        for (Item i : list) {
            sb.append(i.name)
                    .append("|").append(i.buyPrice)
                    .append("|").append(i.sellPrice)
                    .append("|").append(i.profit)
                    .append("|").append(i.profitPerHour)
                    .append(";");
        }
        return sb.toString();
    }

    @Override
    public int getRowCount() { return items.size(); }

    @Override
    public int getColumnCount() { return columnNames.length; }

    @Override
    public String getColumnName(int column) { return columnNames[column]; }

    @Override
    public Object getValueAt(int row, int col) {
        Item item = items.get(row);
        return switch (col) {
            case 0 -> item.name;
            case 1 -> nf.format((long) item.buyPrice);
            case 2 -> nf.format((long) item.sellPrice);
            case 3 -> nf.format((long) item.profit);
            case 4 -> nf.format((long) item.profitPerHour);
            case 5 -> nf.format((long) item.marginPercent);
            case 6 -> nf.format(item.buyVolume);
            case 7 -> nf.format(item.sellVolume);
            case 8 -> item.profitPerCoin; // usually small decimal, leave as-is
            case 9 -> nf.format((long) item.score());
            default -> "";
        };
    }


    @Override
    public Class<?> getColumnClass(int col) {
        return (col == 0) ? String.class : Double.class;
    }
}
