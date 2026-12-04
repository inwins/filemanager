# Keep file model classes used through reflection-free code paths.
-dontwarn org.jetbrains.annotations.**
-dontwarn javax.el.**
-dontwarn org.ietf.jgss.**
-dontwarn net.engio.mbassy.**
-dontwarn com.hierynomus.**
-keep class jcifs.** { *; }
-dontwarn jcifs.**

# jcifs-ng (and smbj NTLM) obtain MD4/HMAC/RC4 through the BouncyCastle JCE
# provider. R8 must not strip or rename the provider's algorithm mappings.
-keep class org.bouncycastle.** { *; }
-keep interface org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**
