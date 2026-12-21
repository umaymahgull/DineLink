# Firestore turns documents into our model classes by reflection,
# so R8 must not rename or remove them (Section 3.4).
-keep class com.dinelink.core.model.** { *; }
-keepclassmembers class com.dinelink.core.model.** { *; }
-keepattributes Signature,*Annotation*
# OkHttp / Picasso optional dependencies
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn com.squareup.okhttp.**
