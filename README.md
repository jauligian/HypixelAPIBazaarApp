# Hypixel SkyBlock Bazaar Monitor

A simple desktop application that monitors Hypixel SkyBlock's Bazaar data using the Hypixel API. It fetches product prices and statistics, computes profitability metrics, and displays them in a sortable table.

## Features

- Retrieves live Bazaar product data from the Hypixel API
- Calculates profit, margin, profit per hour, and a custom score for each item
- Filters items based on profit, margin, velocity, and score thresholds
- Sortable table columns and with automatic or optional manual refresh
- Dark-themed Nimbus UI with cell coloring based on item score
- Capital allocation helper for calculating potential profit
- Click item name to copy Bazaar command to clipboard to paste in chat in-game

## Requirements

- Java 17 or later
- Maven for building the project

- A valid Hypixel API key is NOT needed currently but for the future it may be (set via `HYPIXEL_API_KEY` environment variable or `-DapiKey` system property, can get a key here https://developer.hypixel.net/)

## Building

```bash
mvn clean package
```

The `mvn package` step now configures the JAR manifest with the main class so you can run it directly. If you hit a "no main manifest attribute" error, make sure you've rebuilt with `mvn clean package`.

## Running

After building, run the application using the generated JAR:

```bash
java -jar target/HypixelAPIBazaarApp-1.0-SNAPSHOT.jar
```

Alternatively, you can launch via Maven without creating a jar:

```bash
mvn exec:java -Dexec.mainClass="org.example.BazaarGuiApp"
```

Optionally specify the API key (Not needed currently):

```bash
java -jar target/HypixelAPIBazaarApp-1.0-SNAPSHOT.jar -DapiKey=your_api_key_here
```

## Usage

- The app refreshes automatically every minute.
- Use the dropdown or click column headers to sort data.
- Enter capital amount and select an item then click "Calc" to estimate profit.
- Select an item to copy `/bz <product>` command to clipboard.

## License

This project is provided as-is. Modify and distribute freely.
