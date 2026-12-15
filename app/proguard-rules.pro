# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# SLF4J API without a binding (common with transitive libs); suppress R8 missing-class errors.
# See app/build/outputs/mapping/release/missing_rules.txt after a failed release build.
-dontwarn org.slf4j.impl.StaticLoggerBinder
-dontwarn org.slf4j.impl.StaticMDCBinder
# Samsung Pay SDK (bundled in com.amwal-pay:amwal_sdk). Its payment/card classes are
# Parcelables passed to the Samsung Wallet app over IPC, so they must not be renamed/stripped.
-keep class com.samsung.android.sdk.** { *; }
-keep interface com.samsung.android.sdk.** { *; }
-dontwarn com.samsung.android.sdk.**
-keep class com.amwalpay.sdk.SamsungPayHandler { *; }
