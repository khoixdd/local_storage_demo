# Android Secure Storage Lab

An educational Android application demonstrating and comparing different data storage mechanisms, focusing on security and raw file inspection. This project illustrates how sensitive information looks when stored insecurely versus when protected by encryption.

##  Overview

This lab provides a side-by-side comparison of three storage strategies:

1.  **SharedPreferences**: The traditional (and insecure for sensitive data) key-value storage. Stores data in plain-text XML.
2.  **Plain DataStore**: The modern replacement for SharedPreferences. While it offers better performance and consistency, it does not provide encryption by default.
3.  **Encrypted DataStore**: A secure implementation using **Jetpack DataStore** wrapped with **Google Tink (AEAD)** encryption, with the master key protected by the **Android Keystore**.

## Features

-   **Comparative Analysis**: Observe the behavior of three different storage modes within a single UI.
-   **Raw File Inspection**: A "security audit" feature that reads the backing files (`.xml` and `.bin`) directly from the app's internal storage to show whether secrets (like refresh tokens) are visible to an attacker with file-system access.
-   **Modern Tech Stack**:
    -   **Jetpack Compose**: Declarative UI.
    -   **Jetpack DataStore**: Robust, transactional data storage.
    -   **Google Tink**: Multi-platform library for cryptographic tasks.
    -   **Android Keystore**: Hardware-backed protection for cryptographic keys.

## Storage Implementation Details

### 1. SharedPreferences
-   **File Path**: `/shared_prefs/insecure_demo.xml`
-   **Format**: XML.
-   **Security**: None. Anyone with root access or a physical backup can read the contents.

### 2. Plain DataStore
-   **File Path**: `/files/datastore/plain_secret.bin`
-   **Format**: Custom binary format (via `DemoSecretSerializer`).
-   **Security**: Obfuscated but not encrypted. String literals are often still visible in the binary file.

### 3. Encrypted DataStore
-   **File Path**: `/files/datastore/encrypted_secret.bin`
-   **Format**: Encrypted binary.
-   **Implementation**: Uses `AeadSerializer` from `androidx.datastore:datastore-tink`.
-   **Key Management**: 
    -   **Keyset**: Stored in SharedPreferences but encrypted.
    -   **Master Key**: Stored in the Android Keystore system.

##  How to Use

1.  **Save All**: Writes a synthetic payload (username, refresh token, account tier) to all three storage types.
2.  **Inspect Files**: Triggers a manual read of the raw files. It checks for the existence of the "secret token" within the raw bytes and displays a HEX/ASCII preview.
    -   *Expected Result*: The token is visible in SharedPreferences and Plain DataStore, but **not** in Encrypted DataStore.
3.  **Read All**: Demonstrates that the application can seamlessly retrieve and decrypt (if necessary) the data using standard APIs.
4.  **Clear Values**: Wipes the data to reset the lab state.

##  Requirements

-   **Android Studio** Ladybug or newer.
-   **Compile SDK**: 37 (to support the latest AndroidX libraries).
-   **Target SDK**: 36.
-   **Min SDK**: 24.
-   **Dependencies**:
    -   `androidx.datastore:datastore`
    -   `androidx.datastore:datastore-tink`
    -   `com.google.crypto.tink:tink-android`

##  Disclaimer

This application is for **educational purposes only**. The "Raw File Inspection" feature accesses internal storage files directly, which is a practice strongly discouraged in production applications. Always use high-level APIs like `DataStore` or `EncryptedSharedPreferences` for data persistence.
