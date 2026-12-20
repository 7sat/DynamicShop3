# GEMINI.md

## Project Overview

This project, DynamicShop, is a Minecraft server plugin for Spigot/Paper that allows server administrators to create highly customizable, GUI-based shops for players. The standout feature is its dynamic pricing system, where item prices can fluctuate based on supply and demand (stock).

It's a Maven-based Java project and supports various Minecraft versions from 1.16.5 to 1.21.5.

### Key Features:
- **GUI-Based Shops:** All interactions are through in-game menus, providing a user-friendly experience.
- **Dynamic Pricing:** Item prices can automatically adjust based on how much is bought or sold.
- **Multiple Currencies:** Supports standard economy plugins via Vault, as well as Jobs Reborn points and PlayerPoints.
- **Transaction Logging:** Keeps a record of shop transactions.
- **Extensive Configuration:** Admins can customize almost every aspect of the shops, from layout and taxes to item-specific settings.
- **Public API:** Provides an API (`DynaShopAPI`) for other plugins to integrate with its shop system.

### Core Technologies:
- **Language:** Java 8
- **Build Tool:** Maven
- **Server API:** Spigot/Paper
- **Dependencies:** Vault (required), PlaceholderAPI, Jobs Reborn, PlayerPoints (optional integrations).

## Building and Running

### Building from Source

The project is built using Apache Maven.

1.  **Prerequisites:**
    *   Java Development Kit (JDK) 8
    *   Apache Maven

2.  **Build Command:**
    Navigate to the project root directory and run the following command:
    ```sh
    mvn clean install
    ```
    This will compile the source code, run tests, and package the plugin into a `.jar` file in the `target/` directory.

### Running the Plugin

1.  Copy the generated `DynamicShop-VERSION.jar` from the `target/` directory into the `plugins/` folder of your Spigot/Paper Minecraft server.
2.  Ensure you have the [Vault](https://www.spigotmc.org/resources/vault.34315/) plugin installed, as it is a required dependency.
3.  Start your Minecraft server. The plugin will generate its default configuration files in the `plugins/DynamicShop/` directory on the first run.

## Development Conventions

### Code Structure

- **Main Package:** `me.sat7.dynamicshop`
- **Main Class:** `DynamicShop.java` is the plugin's entry point, handling initialization, command registration, and event listeners.
- **Commands:** Command logic is organized in the `commands/` package. `CMDManager` initializes and maps all command strings to their respective handler classes.
- **GUIs:** The `guis/` package contains classes for each in-game inventory interface (e.g., `Shop.java`, `ItemTrade.java`). `UIManager.java` manages the lifecycle of these GUIs for players.
- **Configuration:**
    - `files/CustomConfig.java` provides a wrapper for managing YAML configuration files.
    - Shop data is stored as individual `.yml` files in the `Shop/` directory.
    - The main `config.yml` controls global plugin settings.
- **API:** `DynaShopAPI.java` offers a set of static methods for external plugins to safely interact with DynamicShop's features.

### Commands
- The primary administrative command is `/ds` (alias for `/dynamicshop`).
- Player-facing commands include `/shop` to open the shop interface and `/sell` for quick selling.
- Tab completion is handled by `TabCompleteUtil.java`.

### Contribution Guidelines
While there isn't a formal `CONTRIBUTING.md`, the workflow in `.github/workflows/ds.yml` indicates that changes are built and tested via Maven on push and pull requests to the `master` branch. The code is well-structured, and contributions should follow the existing patterns for commands, GUIs, and utility classes.
