# Amwal Pay SDK Integration Guide

This guide demonstrates how to integrate the Amwal Pay SDK (version 1.0.70) into your Android application.

## Table of Contents
- [Prerequisites](#prerequisites)
- [Dependencies](#dependencies)
- [Setup](#setup)
- [Native ABIs](#native-abis)
- [Implementation](#implementation)
- [Configuration](#configuration)
- [Usage Example](#usage-example)
- [Transaction Types](#transaction-types)
- [Environment Support](#environment-support)
- [Security](#security)

## Prerequisites

- Android Studio Arctic Fox or newer
- Minimum SDK version: 24
- Target SDK version: 35
- Kotlin version: 2.0.0 or higher
- Gradle version: 8.8.0 or higher

## Dependencies

1. Configure your project's `settings.gradle.kts` with the required repositories:

```kotlin
pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
        maven {
            url = uri("https://storage.googleapis.com/download.flutter.io")
        }
    }
}
```

2. Add the following dependency to your app's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.amwal-pay:amwal_sdk:1.1.113")
}
```

## Setup

1. Add the required permissions to your `AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.INTERNET"/>
<uses-permission android:name="android.permission.NFC"/>
<uses-feature android:name="android.hardware.nfc" android:required="true"/>
```

2. Initialize the SDK in your application:

```kotlin
private val amwalSDK by lazy { AmwalSDK() }
```

3. **Release signing (optional):** Release builds fall back to the local Android debug keystore by default so the example builds out of the box.
   To sign release builds with your own keystore, add an untracked `key.properties` file at the project root with `storeFile` (path relative to the project root or absolute), `storePassword`, `keyAlias`, and `keyPassword` (or set `CM_KEYSTORE_PATH`, `CM_KEYSTORE_PASSWORD`, `CM_KEY_ALIAS`, and `CM_KEY_PASSWORD` in CI).
   Tester builds distributed from CI require a signing keystore configured in CI for in-place updates and Samsung Pay.

## Native ABIs

Limiting which CPU architectures ship in your **release** APK keeps download size smaller: native `.so` libraries are duplicated per ABI, so dropping emulator-only slices (`x86` / `x86_64`) reduces the packaged footprint.

**The `amwalsdk` library module already restricts its own native code** to production architectures (`arm64-v8a` and `armeabi-v7a`) via `abiFilters` in its `build.gradle.kts`. This prevents the SDK itself from contributing emulator-only slices to your app.

**Additionally, in your app's `app/build.gradle` (Kotlin DSL: `app/build.gradle.kts`), you should also apply `abiFilters`** so the release APK only includes supported architectures and stays smaller:

```kotlin
// Kotlin DSL (build.gradle.kts)
android {
    defaultConfig {
        ndk {
            // Exclude x86/x86_64 (emulator-only); smaller release APK
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }
}
```

```gradle
// Groovy DSL (build.gradle)
android {
    defaultConfig {
        ndk {
            // Exclude x86/x86_64 (emulator-only); smaller release APK
            abiFilters 'arm64-v8a', 'armeabi-v7a'
        }
    }
}
```

## Implementation

Obtain your Merchant ID, Terminal ID, and Secret Key (Secure Hash) from the Amwal Pay merchant portal (or Amwal Pay onboarding support for SIT/UAT credentials).
Enter the Secret Key in the example app at runtime, or prefill it at build time via `-PamwalSecureHash=<your_key>` or the `AMWAL_SECURE_HASH` environment variable.

### 1. Session Token Generation (This needs to be generated from from backend side, The API to generate SessionToken is mentioned in Section 4)

First, you need to generate a session token using the following code:

```kotlin
val sessionToken = networkClient.fetchSessionToken(
    env = AmwalSDK.Config.Environment.UAT, // or SIT, PROD
    merchantId = "YOUR_MERCHANT_ID",
    customerId = null, // Optional
    secureHashValue = "YOUR_SECURE_HASH"
)
```

### 2. SDK Configuration

Configure the SDK with the required parameters:

#### UUID Generation

If you need to generate a custom transaction ID, you can use the built-in UUID generator:

```kotlin
// Generate a UUID for transaction ID
val transactionId = AmwalSDK.Config.generateTransactionId()

// Or generate a custom UUID manually
val customUUID = UUID.randomUUID().toString().lowercase()
```

The UUID generator creates lowercase UUIDs ensuring compatibility with the payment system.

#### Addition Values Configuration

The SDK supports `additionValues` parameter for passing custom key-value pairs that can be used for various SDK functionalities including UI customization and payment flow control.

##### Default Addition Values

The SDK automatically provides default values:
- `merchantIdentifier`: "merchant.applepay.amwalpay" (used for Apple Pay configuration)

##### Available Configuration Options

###### UI Customization
- **`useBottomSheetDesign`**: `"true"` | `"false"` (default: `"false"`)
  - Controls the payment screen design
  - `"true"`: Uses the newer bottom sheet design (v2) - slides up from bottom covering 90% of screen
  - `"false"`: Uses the original full-screen design

- **`primaryColor`**: Hex color string (e.g., `"#FF5733"`)
  - Sets the primary theme color for the SDK UI

- **`secondaryColor`**: Hex color string (e.g., `"#33FF57"`)
  - Sets the secondary theme color for the SDK UI

###### Payment Flow
- **`ignoreReceipt`**: `"true"` | `"false"` (default: `"false"`)
  - Controls whether to show the receipt screen after transaction
  - `"true"`: Skips the receipt display
  - `"false"`: Shows the receipt screen

- **`merchantIdentifier`**: String (default: `"merchant.applepay.amwalpay"`)
  - Apple Pay merchant identifier for iOS compatibility

- **`walletFullCycleProvider`**: `"google_pay"` | `"samsung_pay"` (default: `"google_pay"`)
  - Android only. Selects which wallet the digital-wallet transaction type opens. See [Google Pay & Samsung Pay](#google-pay--samsung-pay)

##### Usage Examples

```kotlin
// Using default additionValues
val config = AmwalSDK.Config(
    environment = AmwalSDK.Config.Environment.UAT,
    sessionToken = sessionToken,
    currency = AmwalSDK.Config.Currency.OMR,
    amount = "100",
    merchantId = "your_merchant_id",
    terminalId = "your_terminal_id",
    locale = Locale("en"),
    customerId = null,
    transactionType = AmwalSDK.Config.TransactionType.CARD_WALLET,
    transactionId = AmwalSDK.Config.generateTransactionId(),
    additionValues = AmwalSDK.Config.generateDefaultAdditionValues()
)

// Using custom additionValues with bottom sheet design and colors
val customAdditionValues = mapOf(
    "merchantIdentifier" to "merchant.custom.identifier",
    "useBottomSheetDesign" to "true",
    "primaryColor" to "#FF5733",
    "secondaryColor" to "#33FF57",
    "ignoreReceipt" to "false"
)

val configWithCustomUI = AmwalSDK.Config(
    environment = AmwalSDK.Config.Environment.UAT,
    sessionToken = sessionToken,
    currency = AmwalSDK.Config.Currency.OMR,
    amount = "100",
    merchantId = "your_merchant_id",
    terminalId = "your_terminal_id",
    locale = Locale("en"),
    customerId = null,
    transactionType = AmwalSDK.Config.TransactionType.CARD_WALLET,
    transactionId = AmwalSDK.Config.generateTransactionId(),
    additionValues = customAdditionValues
)

// Minimal configuration with just bottom sheet design
val minimalCustomValues = mapOf(
    "useBottomSheetDesign" to "true"
)

val minimalConfig = AmwalSDK.Config(
    // ... other required parameters
    additionValues = minimalCustomValues
)
```

**Note:** All boolean values should be passed as strings (`"true"` or `"false"`). Custom `additionValues` will be merged with defaults, with custom values taking precedence.

##### Available Methods

```kotlin
// Generate default addition values
val defaultValues = AmwalSDK.Config.generateDefaultAdditionValues()

// Generate a transaction ID
val transactionId = AmwalSDK.Config.generateTransactionId()
```

#### Configuration Example

```kotlin
val config = AmwalSDK.Config(
    environment = AmwalSDK.Config.Environment.UAT, // or SIT, PROD
    sessionToken = sessionToken,
    currency = AmwalSDK.Config.Currency.OMR, // or other supported currencies
    amount = "1.00",
    merchantId = "YOUR_MERCHANT_ID",
    terminalId = "YOUR_TERMINAL_ID",
    locale = Locale("en"), // or "ar" for Arabic
    customerId = customerId, // Optional
    transactionType = AmwalSDK.Config.TransactionType.CARD_WALLET,
    transactionId = AmwalSDK.Config.generateTransactionId(), // Optional: Auto-generated if null
    additionValues = AmwalSDK.Config.generateDefaultAdditionValues(), // Optional: Custom key-value pairs
    merchantReference = "optional-merchant-reference", // Optional: Merchant reference for transaction tracking
    splitProfileId = "split-rule-profile-guid" // Optional: "By Transaction" split rule profile ID
)
```

### 3. Starting the Payment Flow

```kotlin
amwalSDK.start(
    activity = this,
    config = config,
    onResponse = { response ->
        // Handle the payment response
        when (response) {
            is AmwalSDK.Response.Success -> {
                Log.d("Payment", "Transaction successful: ${response.transactionId}")
            }
            is AmwalSDK.Response.Error -> {
                Log.e("Payment", "Transaction failed: ${response.message}")
            }
            is AmwalSDK.Response.Cancelled -> {
                Log.d("Payment", "Transaction cancelled by user")
            }
        }
    },
    onCustomerId = { customerId ->
        // Handle the customer ID
        StorageClient.saveCustomerId(context, customerId)
    }
)
```

## Configuration

### Config Parameters

- `environment`: Environment to use (UAT, SIT, PROD)
- `sessionToken`: Session token from the backend API
- `currency`: Currency for the transaction (OMR)
- `amount`: Transaction amount as string
- `merchantId`: Your merchant identifier
- `terminalId`: Your terminal identifier
- `locale`: Language locale (en/ar)
- `customerId`: Optional customer identifier
- `transactionType`: Type of transaction (NFC, CARD_WALLET, GOOGLE_PAY). Samsung Pay is selected with `GOOGLE_PAY` plus `walletFullCycleProvider = "samsung_pay"` (see [Google Pay & Samsung Pay](#google-pay--samsung-pay))
- `transactionId`: Optional unique transaction identifier (auto-generated if null)
- `additionValues`: Optional custom key-value pairs for SDK configuration (includes merchantIdentifier for Apple Pay)
- `merchantReference`: Optional merchant reference for transaction tracking
- `splitProfileId`: Optional split rule profile ID (GUID) for transaction-level split settlement. Use it only when the merchant's split rule is configured as **By Transaction**: in the merchant portal, open the merchant's split rules, open the rule, and copy its `profileId` from the rule details. The transaction amount is then settled across the rule's settlement accounts by the rule's percentages. When omitted, the merchant's default settlement applies. Requires `amwal_sdk` 1.1.113 or later.

### Supported Currencies
- OMR (Omani Rial)

### Transaction Types
- NFC (Near Field Communication)
  - Use `TransactionType.NFC` for NFC transactions
  - Requires NFC hardware support
  - Requires NFC permission in manifest
- CARD_WALLET
  - Use `TransactionType.CARD_WALLET` for digital wallet transactions
  - Card-based payments
- GOOGLE_PAY
  - Use `TransactionType.GOOGLE_PAY` for Google Pay transactions (default wallet)
  - Add `"walletFullCycleProvider" to "samsung_pay"` to `additionValues` to open Samsung Pay instead
  - See [Google Pay & Samsung Pay](#google-pay--samsung-pay)

### Google Pay & Samsung Pay

Both wallets use `TransactionType.GOOGLE_PAY`. Google Pay opens by default; Samsung Pay opens when `additionValues` contains `"walletFullCycleProvider" to "samsung_pay"`.

| Wallet | `transactionType` | `additionValues` |
|--------|-------------------|------------------|
| Google Pay (default) | `TransactionType.GOOGLE_PAY` | none, or `"walletFullCycleProvider" to "google_pay"` |
| Samsung Pay | `TransactionType.GOOGLE_PAY` | `"walletFullCycleProvider" to "samsung_pay"` |

```kotlin
// Google Pay
val googlePayConfig = AmwalSDK.Config(
    environment = AmwalSDK.Config.Environment.UAT,
    sessionToken = sessionToken,
    currency = AmwalSDK.Config.Currency.OMR,
    amount = "100.0",
    merchantId = "your_merchant_id",
    terminalId = "your_terminal_id",
    locale = Locale("en"),
    transactionType = AmwalSDK.Config.TransactionType.GOOGLE_PAY,
    additionValues = AmwalSDK.Config.generateDefaultAdditionValues()
)

// Samsung Pay
val samsungPayConfig = AmwalSDK.Config(
    environment = AmwalSDK.Config.Environment.UAT,
    sessionToken = sessionToken,
    currency = AmwalSDK.Config.Currency.OMR,
    amount = "100.0",
    merchantId = "your_merchant_id",
    terminalId = "your_terminal_id",
    locale = Locale("en"),
    transactionType = AmwalSDK.Config.TransactionType.GOOGLE_PAY,
    additionValues = AmwalSDK.Config.generateDefaultAdditionValues() +
        mapOf("walletFullCycleProvider" to "samsung_pay")
)
```

Offer Samsung Pay only on Samsung phones and keep Google Pay as the fallback:

```kotlin
val isSamsung = Build.MANUFACTURER.equals("samsung", ignoreCase = true)
```

#### How the payment runs

- **Google Pay:** the SDK shows the official Google Pay button. The customer taps it and picks a card in the Google Pay sheet.
- **Samsung Pay:** the SDK opens the Samsung Pay sheet straight away, without a button. The customer confirms with fingerprint, PIN or iris.
- The SDK sends the wallet's payment token to Amwal Pay, and the result arrives in your `onResponse` callback, the same as for a card payment. If the customer closes the sheet, no transaction is made.

#### Before you start

Ask Amwal Pay to enable Google Pay and/or Samsung Pay for your merchant ID. The SDK reads the wallet settings (the Google Pay gateway and the Samsung Pay service ID) from your merchant data, so a wallet that is not enabled for the merchant will not open.

#### Google Pay setup

1. **Device:** Google Play services and at least one card saved in Google Wallet.
2. **Manifest:** nothing to add. The SDK already declares `com.google.android.gms.wallet.api.enabled`, which the Google Pay API requires.
3. **Testing:** every environment except `AmwalSDK.Config.Environment.PROD` uses the Google Pay **TEST** environment. Google returns a test token and no card is charged. To see Google's test cards in the sheet, join the [Google Pay test card suite](https://developers.google.com/pay/api/android/guides/resources/test-card-suite) with the test device's Google account.
4. **Production:** `AmwalSDK.Config.Environment.PROD` switches Google Pay to **PRODUCTION**. The SDK pays under Amwal Pay's Google Pay merchant account, so send Amwal Pay your app's package name to get it approved for Google Pay production before you release.
5. **Cards:** Visa, Mastercard, American Express, Discover, JCB and mada.

#### Samsung Pay setup

1. **Create a service** on the [Samsung Pay Partner portal](https://pay.samsung.com/developer) for in-app payments, with your app's package name and signing certificate. The portal gives you a **Service ID**. If it asks for a CSR for the payment gateway, request it from Amwal Pay.
2. **Declare the Service ID** in your app's `AndroidManifest.xml`:
   ```xml
   <application ...>
       <meta-data android:name="spay_service_id" android:value="YOUR_SAMSUNG_PAY_SERVICE_ID" />
   </application>
   ```
   To use a different service per build type, set it with a manifest placeholder in `build.gradle.kts`:
   ```kotlin
   android {
       defaultConfig {
           manifestPlaceholders["spayServiceId"] = "YOUR_SAMSUNG_PAY_SERVICE_ID"
       }
   }
   ```
   and use `android:value="${spayServiceId}"` in the manifest.

   Your merchant must also have Samsung Pay enabled at Amwal Pay: if the merchant data has no Samsung Pay service ID, the payment fails with `Samsung Pay service ID not configured`, even when the manifest declares one. When both exist, the manifest value is used, so it must be the service registered for this package name.

   The SDK already declares `spay_sdk_api_level` and the `SIMPLE_PAY` permission. Don't add `debug_mode` or `spay_debug_api_key`: Samsung no longer uses debug API keys.
3. **Test stage:** a new service starts in *Test* stage. Only Samsung accounts added as testers for the Service ID on the portal can pay, and tester access expires on the date set there. Other accounts see "This app isn't supported by Samsung Pay" (`-6 ERROR_NOT_ALLOWED`).
4. **Release stage:** request release approval for the service on the portal before you go live. Until Samsung approves it, only testers can pay.
5. **Signing:** Samsung Pay checks the app's signing certificate against the one registered for the service. Test with a build signed by that key.
6. **Device:** a Samsung phone with Samsung Wallet set up and a card added. Samsung Pay does not open on emulators or other brands (`-350 ERROR_DEVICE_NOT_SAMSUNG`).
7. **Cards:** Visa, Mastercard, American Express and Discover.
8. **Release builds (R8/ProGuard):** keep the Samsung Pay classes in your app's `proguard-rules.pro`. They are passed to Samsung Wallet over IPC and must not be renamed or removed:
   ```
   -keep class com.samsung.android.sdk.** { *; }
   -keep interface com.samsung.android.sdk.** { *; }
   -dontwarn com.samsung.android.sdk.**
   ```

#### Troubleshooting

For Samsung Pay errors, the SDK's error message includes Samsung's error name and its `errorReason`, which carries the exact cause.

| Symptom | Cause |
|---------|-------|
| "This app isn't supported by Samsung Pay" / `-6 ERROR_NOT_ALLOWED` | The Samsung account is not a tester for the Service ID (or its access expired), or the service is not approved for release. Check `errorReason` |
| `-301 ERROR_SERVICE_ID_INVALID` / `-99 ERROR_PARTNER_INFO_INVALID` | Wrong `spay_service_id` |
| `-303 ERROR_PARTNER_APP_SIGNATURE_MISMATCH` | The app is signed with a different key than the one registered for the service |
| `-306 ERROR_USER_NOT_REGISTERED_FOR_DEBUG` | Test stage: add this Samsung account as a tester |
| `-307 ERROR_SERVICE_NOT_APPROVED_FOR_RELEASE` | The service is still in Test stage |
| `-350 ERROR_DEVICE_NOT_SAMSUNG` | Emulator or non-Samsung device |
| `-351` / `-356` / `-357` | Samsung Wallet is not installed, not set up, or needs an update |
| `Samsung Pay service ID not configured` | Samsung Pay is not enabled for the merchant at Amwal Pay |
| Google Pay button does nothing or the sheet does not open | Google Play services outdated, no card in Google Wallet, or Google Pay not enabled for the merchant |
| Google Pay works in UAT but not in PROD | The app is not yet approved for Google Pay production |

### Environment Support
- SIT (System Integration Testing)
  - Use for initial development and testing
  - Test environment with mock data
- UAT (User Acceptance Testing)
  - Use for pre-production testing
  - Real environment with test data
- PROD (Production)
  - Use for live transactions
  - Real environment with real data

## Security

The SDK implements secure hash generation for API requests. Use the `SecureHashUtil` class to generate secure hashes:

```kotlin
val secureHash = SecureHashUtil.clearSecureHash(
    secretKey = "YOUR_SECRET_KEY",
    data = mutableMapOf(
        "merchantId" to merchantId,
        "customerId" to customerId
    )
)
```

## Error Handling

The SDK provides comprehensive error handling through callbacks. Always implement proper error handling in your application:

```kotlin
try {
    // SDK operations
} catch (e: AmwalSDKException) {
    when (e) {
        is AmwalSDKException.NetworkError -> {
            // Handle network-related errors
            showErrorDialog("Network connection error")
        }
        is AmwalSDKException.InvalidConfiguration -> {
            // Handle configuration errors
            showErrorDialog("Invalid configuration")
        }
        is AmwalSDKException.NFCNotAvailable -> {
            // Handle NFC-related errors
            showErrorDialog("NFC is not available")
        }
        else -> {
            // Handle other errors
            showErrorDialog("An unexpected error occurred")
        }
    }
}
```
### 4. Getting the SDK Session Token and Calculation of Secure Hash to call the API

# Endpoint to Fetch SDKSessionToken

## Environment URLs

### Stage
- **Base URL**: `https://test.amwalpg.com:14443`
- **Endpoint**: `Membership/GetSDKSessionToken`

### Production
- **Base URL**: `https://webhook.amwalpg.com`
- **Endpoint**: `Membership/GetSDKSessionToken`

---

## Description
This endpoint retrieves the SDK session token.

---

## Headers

| Header        | Value              |
|---------------|--------------------|
| Content-Type  | application/json   |

---

## Sample Request

```json
{
  "merchantId": 22914,
  "customerId": "ed520b67-80b2-4e1a-9b86-34208da10e53",
  "requestDateTime": "2025-02-16T12:43:51Z",
  "secureHashValue": "AFCEA6D0D29909E6ED5900F543739975B17AABA66CF2C89BBCCD9382A0BC6DD7"
}
```
## Sample Response

```json
{
  "success": true,
  "message": "Success",
  "data": {
    "sessionToken": "eyJhbGciOiJkaXIiLCJlbmMiOiJBMTI4Q0JDLUhTMjU2In0..3yAPVR3evEwvIdq808M2uQ..."
  }
}
```

## SecureHash

### Overview
HMAC SHA256 hashing ensures data integrity and authenticity between systems.

---

### Prepare Request

1. Order key-value pairs **alphabetically**.
2. Join by `&`, removing the last `&`.
3. **Do not include** `secureHashValue` in the string.
4. Convert the resulting string to a byte array.
5. Generate a secure random key (at least 64 bits).
6. Concatenate the key and the data byte array.
7. Generate a **SHA256** hash.
8. Send the hash with the request as `secureHashValue`.

---

### Example

```json
{
  "merchantId": 22914,
  "customerId": "ed520b67-80b2-4e1a-9b86-34208da10e53",
  "requestDateTime": "2025-02-16T12:43:51Z",
  "secureHashValue": "AFCEA6D0D29909E6ED5900F543739975B17AABA66CF2C89BBCCD9382A0BC6DD7"
}
```
## Best Practices

1. Always use the appropriate environment (UAT/PROD) for your use case
2. Use the correct TransactionType for your payment method
3. Implement proper error handling for all possible scenarios
4. Store sensitive data securely using Android's security best practices
5. Test thoroughly in the test environment before going to production
6. Keep the SDK updated to the latest version
7. Follow the security guidelines provided by Amwal Pay
8. Check for NFC availability before initiating NFC transactions
9. Handle configuration changes and lifecycle events properly

## Support

For technical support or questions, please contact Amwal Pay support team at support@amwal-pay.com

---

**Note**: This documentation is based on SDK version 1.0.70. Please check for updates and new features in newer versions. 
