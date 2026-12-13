# DaySurplus release shrinking rules (R8).
#
# The app is only minified in the release build. Debug builds skip R8 entirely,
# so these rules are the only thing standing between the release APK and
# reflection-based breakage.
#
# See https://developer.android.com/build/shrink-code for the full reference.

# ---------------------------------------------------------------------------
# Gson
# ---------------------------------------------------------------------------
# Gson reads and writes these classes by field-name reflection and they carry no
# @SerializedName annotations, so R8 must not rename or remove their fields.
-keep class com.daysurp.app.domain.model.Transaction { *; }
-keep class com.daysurp.app.domain.model.DailySnapshot { *; }
-keep class com.daysurp.app.data.model.AppBackup { *; }

# The repository parses with `object : TypeToken<List<Foo>>() {}.type`. TypeToken
# resolves the element type through the anonymous subclass's generic signature at
# runtime; without these attributes R8 strips it and Gson throws
# "Missing type parameter", which the repository then reports as an empty list.
# Verified on device: without `Signature` the release build showed an empty
# history and zeroed charts while the debug build was correct.
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# ---------------------------------------------------------------------------
# MPAndroidChart
# ---------------------------------------------------------------------------
# The charts are hosted through AndroidView and configured reflectively by the
# library; keep its public surface intact.
-keep class com.github.mikephil.charting.** { *; }
-dontwarn com.github.mikephil.charting.**

# ---------------------------------------------------------------------------
# Diagnostics
# ---------------------------------------------------------------------------
# Keep line numbers so crash reports from a release build stay actionable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
