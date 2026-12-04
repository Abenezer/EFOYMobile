# Efoy (EFOYMobile) 📱🇪🇹

**Efoy** is an intelligent, modern Android financial management application designed specifically for Ethiopian financial services and mobile money platforms. It automatically parses SMS transaction notifications, enriches transaction data, provides detailed financial analytics, and helps users seamlessly manage their personal finances.

---

## ✨ Features

- 📩 **Automatic SMS Parsing**  
  Real-time interception and extraction of transaction data from financial SMS notifications (supporting **Telebirr**, **Commercial Bank of Ethiopia (CBE)**, **Awash Bank**, and customizable SMS templates).

- 🌐 **Web & Transaction Enrichment**  
  Built-in web scrapers (CBE, Awash, Telebirr) and background `WorkManager` workers automatically fetch and verify full transaction details (such as recipient names and reference IDs) when SMS summaries are incomplete.

- 📊 **Analytics & Reports**  
  Visualize income vs. expense trends, category breakdowns, monthly spending stats, and filterable transaction histories.

- 💳 **Account & Wallet Management**  
  Track multiple bank accounts and mobile wallet balances in one centralized dashboard with automatic balance updating upon parsed transactions.

- 🏷️ **Smart Categorization & Tagging**  
  Organize transactions with tags and categories to keep track of spending habits effortless.

- 📄 **Export Reports (PDF & CSV)**  
  Export formatted financial activity logs, monthly reports, and statement summaries directly to **PDF** (via PDFBox) or **CSV**.

- 🔔 **Interactive Notifications**  
  Quickly tag or edit parsed transactions directly from system notifications without opening the app.

- 🔒 **Privacy-First & On-Device Storage**  
  All personal financial data, SMS records, and transaction history remain stored locally on your device in a secure Room database.

---

## 🛠 Tech Stack & Architecture

- **Language:** [Kotlin](https://kotlinlang.org/)
- **UI Framework:** [Jetpack Compose](https://developer.android.com/jetpack/compose) with [Material 3](https://m3.material.io/)
- **Architecture:** MVVM (Model-View-ViewModel) + Repository Pattern + Clean Architecture
- **Local Persistence:** [Room Database](https://developer.android.com/training/data-storage/room) with KSP schema generation
- **Background Tasks:** [AndroidX WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager)
- **Asynchronous / Reactive:** Kotlin Coroutines & `StateFlow` / `Flow`
- **Paging:** Paging 3 (`androidx.paging.compose`) for high-performance transaction lists
- **Networking & Scraping:** [OkHttp](https://square.github.io/okhttp/) & [Jsoup](https://jsoup.org/)
- **Exporting Tools:** [PDFBox Android](https://github.com/TomRoush/PdfBox-Android)
- **Dependency Management:** Gradle Version Catalogs (`libs.versions.toml`)

---

## 🚀 Getting Started

### Prerequisites

- **Android Studio:** Android Studio Ladybug (2024.2.1) or newer recommended
- **JDK:** Java 17
- **Android SDK:** Compile SDK 36, Target SDK 36, Minimum SDK 24 (Android 7.0+)

### Building from Source

1. **Clone the Repository:**
   ```bash
   git clone https://github.com/Abenezer/EFOYMobile.git
   cd EFOYMobile
   ```

2. **Open in Android Studio:**
   - Launch Android Studio and choose **Open**, selecting the `EFOYMobile` project folder.
   - Allow Gradle to sync dependencies.

3. **Build & Run:**
   - Connect an Android device or start an emulator.
   - Run the `:app` configuration or execute from terminal:
     ```bash
     ./gradlew assembleDebug
     ```

---

## 📄 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.
