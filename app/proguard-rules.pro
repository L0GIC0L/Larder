# Only what is never used goes. Names stay, so that the crash log can be read.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

# kotlinx.serialization
-keepclassmembers @kotlinx.serialization.Serializable class com.l0gic0l.larder.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
