# DynamicShop3 類別關係描述

此文件根據專案的 DOT 架構圖，詳細描述了主要類別之間的關係。

## 核心架構 (Core Architecture)

### `DynamicShop` (主類別)
`DynamicShop` 是插件的進入點，負責初始化和協調所有核心元件。

- **初始化管理器**:
  - `-> CMDManager`: 初始化指令管理器。
  - `-> UIManager`: 初始化GUI管理器。
- **註冊事件**:
  - `-> OnClick`: 註冊GUI點擊事件監聽器。
  - `-> OnSignClick`: 註冊招牌點擊事件監聽器。
  - `-> JoinQuit`: 註冊玩家加入與離開事件監聽器。
- **組合與依賴**:
  - **擁有 (has a)** `CustomConfig` 實例 (`ccSign`)，用於管理招牌數據。
  - **使用 (uses)** `DynaShopAPI` 來執行部分操作。
  - **創建 (creates)** `Root`, `Optional`, `Sell` 等根指令的實例。

---

## 指令處理 (Commands)

### `CMDManager`
指令的中央分發器，管理所有 `/ds` 的子指令。

- **組合 (Composition)**:
  - **擁有 (has a)** 一個 `HashMap`，將指令字串映射到對應的 `DSCMD` 實例。
- **創建 (Creates)**:
  - 在 `Init()` 方法中，創建所有具體指令類別（如 `CreateShop`, `Edit`, `Reload`, `Account` 等）的實例。

### `DSCMD` (抽象指令類)
所有具體指令的父類別，提供了一個通用的指令框架。

- **被繼承 (is inherited by)**:
  - `Account`, `Add`, `AddHand`, `CreateShop`, `DeleteShop`, `Edit`, `Reload` 等所有位於 `commands/shop` 目錄下的具體指令類別都繼承自 `DSCMD`。

---

## GUI 處理 (GUIs)

### `UIManager`
GUI 的核心管理器，負責處理所有與玩家介面相關的邏輯。

- **組合 (Composition)**:
  - **擁有 (has a)** 一個 `HashMap` (`currentUI`)，用於追蹤每個玩家當前開啟的 `InGameUI` 介面。
- **職責**:
  - 接收由 `OnClick` 事件監聽器轉發過來的介面點擊事件。
  - 根據玩家所在的介面，將事件分派給對應的 `InGameUI` 子類別進行處理。

### `InGameUI` (抽象GUI類)
所有圖形化介面的父類別，定義了 GUI 的基本行為。

- **被繼承 (is inherited by)**:
  - `Shop`, `ItemTrade`, `ItemSettings`, `PageEditor`, `ColorPicker`, `LogViewer` 等所有具體的GUI類別都繼承自 `InGameUI`。

### GUI 類別 (例如 `Shop`, `ItemTrade`)
每個 GUI 類別負責一個特定的介面。

- **依賴 (Depends on)**:
  - **`Shop` (商店主介面)**:
    - **使用** `ShopUtil` 來讀取商店和物品數據。
    - **使用** `Calc` 來計算動態價格並顯示。
    - **使用** `DynaShopAPI` 來開啟其他GUI介面 (如 `ItemTrade`, `ShopSettings`)。
  - **`ItemTrade` (物品交易介面)**:
    - **使用** `Buy` 和 `Sell` 類別來執行實際的買賣交易。
  - **`ItemSettings` (物品設定介面)**:
    - **擁有 (has a)** 一個 `DSItem` 物件來暫存正在編輯的物品數據。

---

## 交易與數據 (Transactions & Data)

### `transactions` (交易核心)
處理買賣的商業邏輯。

- **`Buy` / `Sell`**:
  - 包含了執行購買和銷售的具體邏輯。
  - **被 `ItemTrade` GUI 使用**。
  - **依賴** `Calc` 來獲取最終成交價格。
  - **創建 (creates)** `ShopBuySellEvent` 事件，以通知其他插件交易的發生。
- **`Calc`**:
  - 負責所有與價格相關的複雜計算。
  - **被 `Buy`, `Sell`, 和 `Shop` (GUI) 等多個類別使用**。

### `utilities` (工具類)
提供各種輔助功能。

- **`ShopUtil` / `UserUtil`**:
  - 封裝了對商店數據 (`Shop/*.yml`) 和玩家數據 (`User.yml`) 的所有讀寫操作。
  - **依賴** `CustomConfig` 來處理檔案 I/O。
  - **被幾乎所有的高層模組（GUI、Commands、API）廣泛使用**。
- **`CustomConfig`**:
  - 是一個通用的 `.yml` 檔案讀寫工具。
- **`DSItem`**:
  - 一個資料模型 (Data Model)，用於在不同模組之間傳遞一個商店物品的完整數據（價格、庫存、元數據等）。
  - **被 `Add`, `Edit`, `ItemSettings` 等類別創建和使用**。

---

## 外部整合 (External Integration)

### `DynaShopAPI`
作為插件對外的門面 (Facade)，簡化了與外部的互動。

- **依賴 (Depends on)**:
  - **使用** `UIManager` 來為其他插件開啟GUI介面。
  - **使用** `ShopUtil`, `Calc` 等工具類來提供數據查詢服務，如獲取價格、庫存等。

### `economyhook` / `jobshook`
實現了與 `Vault`, `Jobs Reborn`, `PlayerPoints` 等經濟插件的掛鉤。

- **被 `DynamicShop` 主類別在啟動時初始化**。
- **被 `Buy` 和 `Sell` 交易類別用來扣除或增加玩家的非預設貨幣（如經驗、職業點數）**。
