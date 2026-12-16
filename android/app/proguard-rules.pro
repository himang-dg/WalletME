# Model data dipakai Gson (backup/restore) lewat refleksi -> jangan diubah namanya.
-keep class com.himangdg.walletme.data.** { *; }
-keep class com.himangdg.walletme.backup.BackupFile { *; }
-keepattributes Signature, *Annotation*, InnerClasses, EnclosingMethod
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-dontwarn java.lang.invoke.**
