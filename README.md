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

- **`samsungPayFlow`**, **`googlePayFlow`**, **`googlePayAutoOpen`**, **`samsungPayWebScriptUrl`**, **`samsungPayWebDebug`**
  - Control how Samsung Pay and Google Pay open through SmartBox. See [SmartBox options](#options-additionvalues)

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
    splitProfileId = "split-rule-profile-guid", // Optional: "By Transaction" split rule profile ID
    secureHash = "YOUR_MERCHANT_SECRET_KEY" // Required for Samsung Pay / Google Pay (SmartBox)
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
- `secureHash`: Your merchant secret key (the same key used to get the session token), as in the iOS SDK. Required for Samsung Pay and Google Pay, which open through SmartBox and sign their request with it. The SDK masks it in its logs. Requires `amwal_sdk` 1.1.123 or later.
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

Both wallets use `TransactionType.GOOGLE_PAY`. The wallet that opens is chosen by `additionValues["walletFullCycleProvider"]`:

| Wallet | `transactionType` | `additionValues` |
|--------|-------------------|------------------|
| Google Pay (default) | `TransactionType.GOOGLE_PAY` | none, or `"walletFullCycleProvider" to "google_pay"` |
| Samsung Pay | `TransactionType.GOOGLE_PAY` | `"walletFullCycleProvider" to "samsung_pay"` |

```kotlin
// Google Pay
val googlePayConfig = AmwalSDK.Config(
    environment = AmwalSDK.Config.Environment.SIT,
    sessionToken = sessionToken,
    currency = AmwalSDK.Config.Currency.OMR,
    amount = "100.0",
    merchantId = "your_merchant_id",
    terminalId = "your_terminal_id",
    locale = Locale("en"),
    transactionType = AmwalSDK.Config.TransactionType.GOOGLE_PAY,
    additionValues = AmwalSDK.Config.generateDefaultAdditionValues(),
    secureHash = merchantSecretKey // required by the SmartBox wallet flows
)

// Samsung Pay
val samsungPayConfig = AmwalSDK.Config(
    environment = AmwalSDK.Config.Environment.SIT,
    sessionToken = sessionToken,
    currency = AmwalSDK.Config.Currency.OMR,
    amount = "100.0",
    merchantId = "your_merchant_id",
    terminalId = "your_terminal_id",
    locale = Locale("en"),
    transactionType = AmwalSDK.Config.TransactionType.GOOGLE_PAY,
    additionValues = AmwalSDK.Config.generateDefaultAdditionValues() +
        mapOf("walletFullCycleProvider" to "samsung_pay"),
    secureHash = merchantSecretKey // required by the SmartBox wallet flows
)
```

Show a Samsung Pay option only on Samsung devices (`Build.MANUFACTURER.equals("samsung", ignoreCase = true)`) and keep Google Pay as the fallback.

#### How the wallets open: SmartBox Express

Samsung Pay and Google Pay run through **Amwal SmartBox Express** ([Samsung Pay guide](https://amwalpay.om/developers/smartbox/express-samsungpay-implementation/)) inside a WebView that the customer never sees:

1. When the payment starts, the SDK opens a transparent screen over the payment screen and loads SmartBox in a hidden WebView.
2. SmartBox adds its wallet button (`addPayWithSamsungPayButton()` or `addPayWithGooglePayButton()`), and the SDK presses it automatically.
3. Only the wallet's own sheet appears: Samsung Wallet's card and fingerprint sheet, or Google's payment sheet. It appears over your payment screen.
4. SmartBox completes the payment. The SDK shows the receipt and returns the result through `onResponse`.

The customer cancels by closing the wallet sheet or pressing the back button. `onResponse` then receives a cancellation.

**Requirements**

- **`amwal_sdk` 1.1.123 or later.**
- **`secureHash` is required:** set your merchant secret key in `AmwalSDK.Config`, the same key you use to get the session token. The SDK signs the SmartBox request with it (`SecureHash`, HMAC-SHA256) and checks the hash on SmartBox's response. Without it, the payment fails with "requires the merchant secure hash key (secureHashValue)". The SDK masks it in its logs.
- **Merchant reference:** `merchantReference` is sent as SmartBox's `MerchantReference`, or the transaction ID when it is empty.
- **No extra setup in your app:** the SDK already includes the WebView, the Payment Request support Google Pay needs, and the manifest `<queries>` for Google Pay.

**SmartBox per environment**

| `environment` | SmartBox.js | Samsung Pay | Google Pay |
|---------------|-------------|-------------|------------|
| `SIT` | `https://test.amwalpg.com:19443/js/SmartBox.js?v=1.1` | Yes | Yes |
| `UAT` | `https://test.amwalpg.com:7443/js/SmartBox.js?v=1.1` | Yes | Not yet |
| `PROD` | `https://checkout.amwalpg.com/js/SmartBox.js?v=1.1` | Yes | Not yet |

Google Pay through SmartBox is currently only available on SIT. On UAT and PROD the SDK uses the native Google Pay flow by default (see [Native flows](#native-flows)) until SmartBox adds Google Pay there.

##### Options (`additionValues`)

These keys and values are the same as in the Flutter SDK. Pass them as strings.

| Key | Values | Default | Effect |
|-----|--------|---------|--------|
| `samsungPayFlow` | `"native"` | SmartBox | `"native"` uses the native Samsung Pay SDK flow instead of SmartBox. |
| `googlePayFlow` | `"web"`, `"native"` | `"web"` on SIT, `"native"` elsewhere | Which Google Pay flow to use. `"web"` on an environment without SmartBox Google Pay fails with "Google Pay is not available in this SmartBox environment". |
| `googlePayAutoOpen` | `"false"` | opens automatically | `"false"` shows SmartBox's Google Pay button so the customer taps it, instead of opening Google's sheet automatically. |
| `samsungPayWebScriptUrl` | URL | per environment | Loads SmartBox.js from this URL instead of the table above. Used for both wallets. |
| `samsungPayWebDebug` | `"true"` | `"false"` | Shows the SmartBox page instead of keeping it hidden, for troubleshooting. |

```kotlin
additionValues = AmwalSDK.Config.generateDefaultAdditionValues() + mapOf(
    "walletFullCycleProvider" to "samsung_pay",
    // "samsungPayFlow" to "native", // optional: use the native Samsung Pay flow
)
```

##### Response

On success `onResponse` receives the usual purchase data plus:

| Field | Description |
|-------|-------------|
| `provider` | `samsung_pay` or `google_pay` |
| `smartBoxResponse` | SmartBox's `completeCallback` data: `transactionId`, `responseCode`, `amount`, `currencyId`, `merchantId`, `terminalId`, `merchantReference`, `customerId`, `customerTokenId`, `transactionTime` |
| `secureHashVerified` | `true` or `false` when SmartBox's response carried a `secureHashValue` that the SDK checked, `null` when it carried none |

##### Google Pay notes

- Google opens its sheet only after a real tap, so the SDK presses SmartBox's Google Pay button with a native tap on the WebView.
- If Google's sheet doesn't open (the button isn't found within 10 seconds, or the sheet hasn't appeared 6 seconds after the tap), the SDK shows SmartBox's Google Pay button so the customer can tap it.
- If Google Pay reports an error, the SmartBox page stays open with the Google Pay button and an error banner that shows Google's error code, so the customer can try again.

##### Samsung Pay notes

- The dark tint behind the Samsung sheet and its text "After verifying your identity, confirm this payment on the merchant's website" come from Samsung Wallet and cannot be changed.

#### Native flows

These are the flows the SDK used before SmartBox, and they remain available. Use `"samsungPayFlow" to "native"` for Samsung Pay; Google Pay uses its native flow on UAT and PROD, or wherever `"googlePayFlow" to "native"` is set.


##### Google Pay setup (native flow)

- Needs Google Play services and a card saved in Google Wallet on the device.
- The SDK manifest already declares `com.google.android.gms.wallet.api.enabled`; nothing else is required in your manifest.
- Production use needs Google Pay merchant approval for your app. Without it, Google returns error 405: "This merchant has not completed registration to use Google Pay API". The SmartBox flow does not need this approval for your app.

##### Samsung Pay setup (native flow)

1. **Register the app on the Samsung Pay portal** (https://pay.samsung.com/developer) with your app's package name and signing key, and get a **Service ID**.
2. **Declare the Service ID** in the app's `AndroidManifest.xml`:
   ```xml
   <application ...>
       <meta-data android:name="spay_service_id" android:value="YOUR_SAMSUNG_PAY_SERVICE_ID" />
   </application>
   ```
   The SDK already declares `spay_sdk_api_level` and the `SIMPLE_PAY` permission. If `spay_service_id` is not declared, the service ID returned by the merchant API is used.
3. **Test stage:** while the service is in *Test* stage, only Samsung accounts added as testers for that Service ID on the portal can pay (tester access has an expiry date). Other accounts see "this app isn't supported by Samsung Pay" or error `-6 ERROR_NOT_ALLOWED`. No debug API key is needed. Move the service to *Release* before going live.
4. **Device:** a Samsung device with Samsung Wallet / Samsung Pay installed and a card added. Samsung Pay does not open on emulators or non-Samsung devices (error `-350 ERROR_DEVICE_NOT_SAMSUNG`).
5. **Release builds (R8/ProGuard):** keep the Samsung classes:
   ```
   -keep class com.samsung.android.sdk.** { *; }
   -dontwarn com.samsung.android.sdk.**
   ```
   (The React Native package ships these rules in its consumer rules.)

#### Troubleshooting

| Symptom | Cause |
|---------|-------|
| "requires the merchant secure hash key (secureHashValue)" | `secureHash` is not set in `AmwalSDK.Config`, or `amwal_sdk` is older than 1.1.123 |
| SmartBox returns "Security Error." | Wrong secure hash key for this merchant or environment |
| "is not available in this SmartBox environment" | That environment's SmartBox.js has no function for this wallet (Google Pay is SIT only for now) |
| "checkout could not be loaded" | SmartBox.js could not load: check the device's internet connection |
| Google Pay error banner with a code (for example `DEVELOPER_ERROR`) | Google rejected the request; send the code to the Amwal SmartBox team |
| Error 405 "merchant has not completed registration" | Native Google Pay flow without Google Pay approval for your app; use the SmartBox flow on SIT or get approval |
| Samsung Pay "not supported" (native flow) | Service ID not registered for this package, tester account not added or expired, or device is not Samsung |
| `-6 ERROR_NOT_ALLOWED` (native flow) | Test-stage access: add the tester's Samsung account on the portal; read `errorReason` for detail |
| `-350 ERROR_DEVICE_NOT_SAMSUNG` (native flow) | Emulator or non-Samsung device |
| Google Pay sheet does not open | Google Play services outdated, or no card in Google Wallet |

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
