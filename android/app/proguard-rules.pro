# Keep org.json reflection-free usage safe (it is part of the Android platform — no rules needed).
# OkHttp: keep platform warnings quiet
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
