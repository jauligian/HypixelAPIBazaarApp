package org.example;

import net.hypixel.api.HypixelAPI;
import net.hypixel.api.apache.ApacheHttpClient;
import net.hypixel.api.reply.skyblock.SkyBlockBazaarReply;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.text.NumberFormat;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;

public class BazaarGuiApp {

    public static final HypixelAPI API;
    static {
        API = new HypixelAPI(new ApacheHttpClient(UUID.fromString(getApiKey())));
    }

    private String sortMethod = "Profit"; // default
    private boolean sortAscending = false; // default: descending

    private final BazaarTableModel tableModel = new BazaarTableModel();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    private JLabel statusLabel;
    private JComboBox<String> sortDropdown;

    private final Map<String, List<Double>> profitHistory = new HashMap<>();//not in use yet
    private JTextField capitalField;
    private JLabel capitalResultLabel;
    private JTable table;

    private final NumberFormat nf = NumberFormat.getInstance();

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            BazaarGuiApp app = new BazaarGuiApp();
            app.createAndShowGui();
            app.startBackgroundRefresh();
        });
    }

    private void applyDarkTheme() {
        UIManager.put("control", new Color(45, 45, 45));
        UIManager.put("info", new Color(60, 63, 65));
        UIManager.put("nimbusBase", new Color(18, 30, 49));
        UIManager.put("nimbusAlertYellow", new Color(248, 187, 0));
        UIManager.put("nimbusDisabledText", new Color(128, 128, 128));
        UIManager.put("nimbusFocus", new Color(115, 164, 209));
        UIManager.put("nimbusGreen", new Color(176, 179, 50));
        UIManager.put("nimbusInfoBlue", new Color(66, 139, 221));
        UIManager.put("nimbusLightBackground", new Color(43, 43, 43));
        UIManager.put("nimbusOrange", new Color(191, 98, 4));
        UIManager.put("nimbusRed", new Color(169, 46, 34));
        UIManager.put("nimbusSelectedText", new Color(255, 255, 255));
        UIManager.put("nimbusSelectionBackground", new Color(104, 93, 156));
        UIManager.put("text", new Color(230, 230, 230));
    }

    private void createAndShowGui() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ignored) {}

        applyDarkTheme();

        JFrame frame = new JFrame("Hypixel SkyBlock Bazaar Monitor");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLayout(new BorderLayout());

        // ---------------- TOP CONTROL PANEL ----------------
        JPanel controlPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));

        sortDropdown = new JComboBox<>(new String[]{"Profit", "ProfitPerHour", "Score"});
        sortDropdown.addActionListener(e -> {
            sortMethod = (String) sortDropdown.getSelectedItem();
            sortAscending = false; // default to descending when picking from dropdown
            manualRefresh();
        });

        JButton refreshButton = new JButton("Refresh Now");
        refreshButton.addActionListener(e -> manualRefresh());

        controlPanel.add(new JLabel("Sort by:"));
        controlPanel.add(sortDropdown);
        controlPanel.add(refreshButton);

        // ----- CAPITAL ALLOCATION HELPER -----
        controlPanel.add(new JLabel("Capital:"));

        capitalField = new JTextField("500000000", 10); // default 10m
        controlPanel.add(capitalField);

        JButton calcButton = new JButton("Calc");
        controlPanel.add(calcButton);

        capitalResultLabel = new JLabel(" ");
        controlPanel.add(capitalResultLabel);

        // When user clicks "Calc"
        calcButton.addActionListener(e -> calculateCapital());


        frame.add(controlPanel, BorderLayout.NORTH);

        // ---------------- TABLE ----------------
        table = new JTable(tableModel);
        table.setFillsViewportHeight(true);
        frame.add(new JScrollPane(table), BorderLayout.CENTER);

        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                if (row >= 0) {
                    String productId = table.getValueAt(row, 0).toString();
                    String command = "/bz " + productId;

                    // Copy to clipboard
                    Toolkit.getDefaultToolkit()
                            .getSystemClipboard()
                            .setContents(new java.awt.datatransfer.StringSelection(command), null);
                }
            }
        });

        // Allow clicking on table headers to sort by that column
        table.getTableHeader().addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                int viewCol = table.columnAtPoint(e.getPoint());
                if (viewCol < 0) return;
                int modelCol = table.convertColumnIndexToModel(viewCol);

                String newMethod = switch (modelCol) {
                    case 0 -> "Name";
                    case 1 -> "BuyPrice";
                    case 2 -> "SellPrice";
                    case 3 -> "Profit";
                    case 4 -> "ProfitPerHour";
                    case 5 -> "MarginPercent";
                    case 6 -> "BuyVolume";
                    case 7 -> "SellVolume";
                    case 8 -> "ProfitPerCoin";
                    case 9 -> "Score";
                    default -> null;
                };

                if (newMethod == null) return;

                // Toggle ascending if clicking same column, otherwise default to descending
                if (newMethod.equals(sortMethod)) {
                    sortAscending = !sortAscending;
                } else {
                    sortMethod = newMethod;
                    sortAscending = false; // default to descending for new columns
                }

                // Sync dropdown when applicable
                switch (newMethod) {
                    case "Profit" -> sortDropdown.setSelectedItem("Profit");
                    case "ProfitPerHour" -> sortDropdown.setSelectedItem("ProfitPerHour");
                    case "Score" -> sortDropdown.setSelectedItem("Score");
                }

                manualRefresh();
            }
        });

        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable table, Object value, boolean isSelected,
                    boolean hasFocus, int row, int column) {

                Component c = super.getTableCellRendererComponent(
                        table, value, isSelected, hasFocus, row, column);

                Item item = tableModel.getItemAt(row);
                double score = item.score();

                if (column == 0) {
                    setHorizontalAlignment(SwingConstants.LEFT); // product name
                } else {
                    setHorizontalAlignment(SwingConstants.RIGHT); // all numbers
                    }

                if (!isSelected) {
                    // tightened thresholds so fewer items are treated as "green"
                    if (score >= 15) {
                        c.setBackground(new Color(60, 80, 60)); // dark green
                    } else if (score >= 8) {
                        c.setBackground(new Color(80, 80, 40)); // dark yellow
                    } else {
                        c.setBackground(new Color(50, 50, 50)); // default dark row
                    }
                    c.setForeground(Color.WHITE);
                } else {
                    c.setBackground(new Color(104, 93, 156)); // Nimbus selection color
                    c.setForeground(Color.WHITE);
                }

                return c;
            }
        });


        // ---------------- STATUS BAR ----------------
        statusLabel = new JLabel("Initializing...");
        frame.add(statusLabel, BorderLayout.SOUTH);

        frame.setSize(900, 600);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);

        tableModel.setStatusLabel(statusLabel);
    }

    // Manual refresh triggered by button or sort change
    private void manualRefresh() {
        CompletableFuture.runAsync(this::fetchAndUpdate);
    }

    private void startBackgroundRefresh() {
        int refreshSeconds = 60;
        scheduler.scheduleAtFixedRate(this::fetchAndUpdate, 0, refreshSeconds, TimeUnit.SECONDS);
    }

    private void fetchAndUpdate() {
        try {
            List<Item> items = getItems();

            // Sorting (supports multiple column-based sort methods and ascending toggle)
            items.sort((p1, p2) -> {
                double v1 = 0, v2 = 0;
                int result = 0;
                switch (sortMethod) {
                    case "BuyPrice":
                        v1 = p1.buyPrice; v2 = p2.buyPrice; break;
                    case "SellPrice":
                        v1 = p1.sellPrice; v2 = p2.sellPrice; break;
                    case "Profit":
                        v1 = p1.profit; v2 = p2.profit; break;
                    case "ProfitPerHour":
                        v1 = p1.profitPerHour; v2 = p2.profitPerHour; break;
                    case "MarginPercent":
                        v1 = p1.marginPercent; v2 = p2.marginPercent; break;
                    case "BuyVolume":
                        v1 = p1.buyVolume; v2 = p2.buyVolume; break;
                    case "SellVolume":
                        v1 = p1.sellVolume; v2 = p2.sellVolume; break;
                    case "ProfitPerCoin":
                        v1 = p1.profitPerCoin; v2 = p2.profitPerCoin; break;
                    case "Score":
                        v1 = p1.score(); v2 = p2.score(); break;
                    case "Name":
                        // string comparison
                        result = p1.name.compareToIgnoreCase(p2.name);
                        break;
                    default:
                        return 0;
                }

                if ("Name".equals(sortMethod)) {
                    return sortAscending ? result : -result;
                }

                // numeric comparison
                int cmp = Double.compare(v1, v2);
                return sortAscending ? cmp : -cmp;
            });

            SwingUtilities.invokeLater(() -> tableModel.updateItemsIfChanged(items));

            for (Item item : items) {
                profitHistory.putIfAbsent(item.name, new ArrayList<>());
                profitHistory.get(item.name).add(item.profit);

                // Limit history to last 100 entries
                if (profitHistory.get(item.name).size() > 100)
                    profitHistory.get(item.name).removeFirst();
            }

        } catch (Exception e) {
            SwingUtilities.invokeLater(() -> statusLabel.setText("Error: " + e.getMessage()));
        }
    }

    private List<Item> getItems() throws InterruptedException, ExecutionException {
        CompletableFuture<SkyBlockBazaarReply> futureReply = API.getSkyBlockBazaar();
        SkyBlockBazaarReply bazaarReply = futureReply.get();

        Map<String, SkyBlockBazaarReply.Product> products = bazaarReply.getProducts();
        List<Item> items = new ArrayList<>();

        for (Map.Entry<String, SkyBlockBazaarReply.Product> entry : products.entrySet()) {
            Item item = new Item(entry.getKey(), entry.getValue());

            switch (sortMethod) {
                case "Profit":
                    if (item.goodMargins()) items.add(item);
                    break;

                case "ProfitPerHour":
                    if (item.goodProfitPerHour()) items.add(item);
                    break;

                case "Score":
                    if (item.goodScore()) items.add(item);
                    break;

                default:
                    // When sorting by other columns, include all items
                    items.add(item);
                    break;
            }
        }
        return items;
    }

    private void calculateCapital() {
        try {
            double capital = Double.parseDouble(capitalField.getText());

            int row = table.getSelectedRow();
            if (row < 0) {
                capitalResultLabel.setText("Select an item first");
                return;
            }

            Item item = tableModel.getItemAt(row);

            if (item.buyPrice <= 0) {
                capitalResultLabel.setText("Invalid buy price");
                return;
            }

            int maxQty = (int) (capital / item.buyPrice);
            double expectedProfit = maxQty * item.profit;

            capitalResultLabel.setText(
                    "Max Qty: " + maxQty + " | Profit: " + nf.format((int) expectedProfit)
            );

        } catch (Exception ex) {
            capitalResultLabel.setText("Invalid capital amount");
        }
    }
    private static String getApiKey() { 
        String apiKey = System.getenv("HYPIXEL_API_KEY");
        if (apiKey != null) {
            return apiKey;
        }
// From what I can tell an API key is not needed for the bazaar endpoint, 
// but this can be useful for future expansion
        return System.getProperty("apiKey", "64bd424e-ccb0-42ed-8b66-6e42a135afb4"); // arbitrary key, replace with your own to test or use the property
    }
}
