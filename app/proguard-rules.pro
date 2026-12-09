# LinkDeck ProGuard 규칙 (현재 minify 비활성화 상태의 기본 세트)
-keepattributes *Annotation*, InnerClasses
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.jsoup.**
-keep class org.jsoup.** { *; }
-keep class com.linkdeck.app.data.** { *; }
