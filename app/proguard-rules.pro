# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class app.betterfiretv.**$$serializer { *; }
-keepclassmembers class app.betterfiretv.** { *** Companion; }
-keepclasseswithmembers class app.betterfiretv.** { kotlinx.serialization.KSerializer serializer(...); }
