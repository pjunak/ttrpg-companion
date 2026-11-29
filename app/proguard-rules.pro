# R8 rules for release builds. Shrinking removes unused code and resources,
# while `-dontobfuscate` keeps readable class and method names for this public
# repository (better diagnostics and avoids false-positive Play Protect flags
# on sideloaded APKs). OkHttp, Coil and Hilt ship their own consumer rules;
# kotlinx.serialization needs its generated serializers kept.

-dontobfuscate
-keepattributes *Annotation*, InnerClasses, SourceFile, LineNumberTable
-dontnote kotlinx.serialization.**

-keepclassmembers class eu.junak.ttrpg.companion.** {
    *** Companion;
}
-keepclasseswithmembers class eu.junak.ttrpg.companion.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class eu.junak.ttrpg.companion.**$$serializer { *; }
