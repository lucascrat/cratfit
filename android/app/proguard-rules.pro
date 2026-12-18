# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.fitcrat.app.data.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.fitcrat.app.data.**$$serializer { *; }

# classes serializaveis fora do pacote data
-keep,includedescriptorclasses class com.fitcrat.app.**$$serializer { *; }
-keepclassmembers class com.fitcrat.app.** {
    *** Companion;
}

# login com Google (Credential Manager carrega o provedor por reflexao)
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
