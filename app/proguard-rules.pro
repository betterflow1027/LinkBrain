# LinkDeck R8 규칙
# release 빌드는 isMinifyEnabled = true, isShrinkResources = true 로 동작한다.

# 애노테이션·시그니처·내부 클래스 정보 유지 (리플렉션/직렬화 대비)
-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature, Exceptions
-renamesourcefileattribute SourceFile
-keepattributes SourceFile, LineNumberTable

# 외부 라이브러리 경고 억제
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.jsoup.**
-dontwarn javax.annotation.**
-dontwarn kotlinx.coroutines.**

# --- 앱 코드 -------------------------------------------------------------
# 모델·저장소·업데이터: org.json 키 문자열과 프로퍼티 이름으로 다루는 클래스들
-keep class com.linkdeck.app.data.** { *; }
-keep class com.linkdeck.app.LinkDeckApp { *; }

# 매니페스트에서 이름으로 참조하는 컴포넌트
-keep class com.linkdeck.app.MainActivity { *; }

# --- JSON (안드로이드 번들 org.json) --------------------------------------
-keep class org.json.** { *; }

# --- HTML 파싱 (Jsoup): 셀렉터·리플렉션으로 문서 구조를 다룬다 ------------
-keep class org.jsoup.** { *; }
-keep interface org.jsoup.** { *; }

# --- OkHttp / Okio -------------------------------------------------------
# 4.x 는 자체 consumer 규칙을 포함하므로 이름 유지가 필요한 부분만 보강한다.
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase
-keep class okhttp3.OkHttpClient { *; }
-keep class okhttp3.Request { *; }
-keep class okhttp3.Response { *; }
-keepclassmembers class okhttp3.internal.platform.Platform {
    public static <methods>;
}

# --- FileProvider (업데이트 APK 를 설치 화면으로 넘길 때) -----------------
-keep class androidx.core.content.FileProvider { *; }
-keep class androidx.core.content.FileProvider$SimplePathStrategy { *; }

# --- 공통 ----------------------------------------------------------------
# enum 이름 기반 조회 보호
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Parcelable / Serializable 계열 (인텐트로 주고받는 값)
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    !static !transient <fields>;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}
